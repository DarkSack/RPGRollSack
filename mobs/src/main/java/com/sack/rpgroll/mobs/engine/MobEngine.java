package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.reskin.EntityReskin;
import com.sack.rpgroll.common.reskin.EntityReskinService;

import com.sack.rpgroll.mobs.api.MobDeathEvent;
import com.sack.rpgroll.mobs.api.MobSpawnEvent;
import com.sack.rpgroll.mobs.condition.MobConditionContext;
import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobLootEntry;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobSkin;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.integration.ItemsIntegration;
import com.sack.rpgroll.mobs.integration.MoneyIntegration;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.integration.QuestsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.Originals;
import com.sack.rpgroll.mobs.rarity.MobRarityResolver;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;


import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Orquesta el ciclo de vida completo de un mob: creación, daño/fases,
 * muerte y loot. Es el único lugar que muta {@link ActiveMobState} y
 * aplica cambios de fase — listeners y la tarea de IA solo llaman a estos
 * métodos.
 */
public class MobEngine {


    private final Plugin plugin;
    private final MobManager mobManager;
    private final MobInstanceService instanceService;
    private final ActionRegistry actionRegistry;
    private final MobConditionEvaluator conditionEvaluator;
    private final MobRarityResolver rarityResolver;

    private final Map<UUID, ActiveMobState> activeMobs = new HashMap<>();
    private final Map<UUID, BossBar> bossBars = new HashMap<>();
    private final Map<UUID, List<Runnable>> rewards = new HashMap<>();

    /** Quiénes pelean con esa criatura; {@code null} = no está en una arena. */
    private java.util.function.Function<LivingEntity, java.util.Collection<Player>> arena = mob -> null;

    public MobEngine(
            Plugin plugin,
            MobManager mobManager,
            MobInstanceService instanceService,
            ActionRegistry actionRegistry,
            MobConditionEvaluator conditionEvaluator,
            MobRarityResolver rarityResolver) {

        this.plugin = plugin;
        this.mobManager = mobManager;
        this.instanceService = instanceService;
        this.actionRegistry = actionRegistry;
        this.conditionEvaluator = conditionEvaluator;
        this.rarityResolver = rarityResolver;
    }

    /** Las salas de otros módulos, como las de una mazmorra. */
    private final List<java.util.function.Function<LivingEntity, java.util.Collection<Player>>> rooms =
            new java.util.ArrayList<>();

    public void arena(java.util.function.Function<LivingEntity, java.util.Collection<Player>> arena) {
        this.arena = arena;
    }

    /**
     * Otro módulo dice con quién pelean sus criaturas: {@code null} si esa no es suya, y vacía si no queda nadie. Saben dónde
     * están esos jugadores, no hacen caso de los demás y conservan su forma de pelear.
     */
    public void addArena(java.util.function.Function<LivingEntity, java.util.Collection<Player>> room) {
        rooms.add(room);
    }

    /** Los únicos a los que puede perseguir y alcanzar, o {@code null} si no pelea en una arena ni en una sala. */
    public java.util.Collection<Player> arenaPlayers(LivingEntity mob) {
        java.util.Collection<Player> fighters = arena.apply(mob);
        return fighters != null ? fighters : roomPlayers(mob);
    }

    /** Solo los de una sala de otro módulo, o {@code null}. */
    public java.util.Collection<Player> roomPlayers(LivingEntity mob) {
        for (var room : rooms) {
            java.util.Collection<Player> fighters = room.apply(mob);
            if (fighters != null) {
                return fighters;
            }
        }
        return null;
    }

    /** Defiende ese sitio: vuelve a él si la alejan más de {@code radius}. Se guarda con la criatura. */
    public void guard(LivingEntity mob, Location home, double radius) {
        com.sack.rpgroll.mobs.ai.AiService.guard(mob, home, radius);
    }

    public Map<UUID, ActiveMobState> getActiveMobs() {
        return activeMobs;
    }

    /**
     * Vuelve a registrar un mob que ya existía en el mundo pero se perdió de
     * {@link #activeMobs}.
     * <p>
     * Minecraft persiste la entidad al descargar su chunk, y su id de
     * definición sobrevive en el PersistentDataContainer — pero el estado de
     * runtime (fases, daño acumulado, bossbar) vive solo en memoria y se
     * perdía al recargar. Sin esto, un jefe que se aleja y vuelve deja de
     * cambiar de fase y de repartir loot por contribución: sigue vivo pero ya
     * no se comporta como jefe.
     *
     * @return el estado restaurado, o vacío si no es un mob del plugin
     */
    public Optional<ActiveMobState> restoreIfMissing(LivingEntity entity) {

        UUID id = entity.getUniqueId();

        if (activeMobs.containsKey(id)) {
            return Optional.of(activeMobs.get(id));
        }

        Optional<MobDefinition> definitionOpt = instanceService.getDefinitionId(entity)
                .flatMap(mobManager::get);

        if (definitionOpt.isEmpty()) {
            return Optional.empty();
        }

        MobDefinition definition = definitionOpt.get();

        // El daño acumulado no se puede recuperar: nunca se persistió. Se
        // arranca de cero, que es preferible a no rastrear nada.
        ActiveMobState state = newState(id, definition);

        if (definition.bossBar().enabled() && !bossBars.containsKey(id)) {
            createBossBar(entity, definition);
        }

        resumePhase(entity, definition, state);

        return Optional.of(state);
    }

    /**
     * La fase guardada sigue: sus atributos viven en la entidad, pero el
     * multiplicador de daño, las habilidades sumadas y la bossbar son memoria.
     */
    private void resumePhase(LivingEntity entity, MobDefinition definition, ActiveMobState state) {

        List<MobPhase> phases = definition.phases();
        int saved = instanceService.getPhaseIndex(entity);
        List<Integer> reached = PhaseEffects.reached(
                phases.stream().map(MobPhase::healthThresholdPercent).toList(), saved);
        if (reached.isEmpty()) {
            return;
        }

        MobPhase phase = phases.get(saved);
        state.setPhaseIndex(saved);
        reached.forEach(index -> state.addSkills(phases.get(index).skills()));
        state.setStatMultipliers(Map.of("damage", PhaseEffects.damageMultiplier(phase.statMultipliers())));
        reached.forEach(index -> state.shed().addAll(phases.get(index).dropParts()));

        if (phase.bossBarTitle() != null || phase.bossBarColor() != null) {
            updateBossBarOverride(entity, phase);
        }
    }

    private ActiveMobState newState(UUID id, MobDefinition definition) {
        ActiveMobState state = new ActiveMobState(id, definition.id(), definition.skills());
        if (definition.flight() != null) {
            state.flight(new com.sack.rpgroll.mobs.flight.Flight(definition.flight()));
        }
        state.parts(definition.parts());
        activeMobs.put(id, state);
        return state;
    }

    /** Le ha pasado algo que su archivo puede escuchar: acciones, frase y habilidades de ese disparador. */
    public void fire(LivingEntity entity, MobTrigger trigger) {
        ActiveMobState state = activeMobs.get(entity.getUniqueId());
        MobDefinition definition = state == null ? null : mobManager.get(state.definitionId()).orElse(null);
        if (definition == null) {
            return;
        }
        LivingEntity target = entity instanceof org.bukkit.entity.Mob mob ? mob.getTarget() : null;
        actionRegistry.executeAll(definition.actionsFor(trigger), new MobActionContext(entity, definition, target));
        say(entity, Dialogues.lines(definition, trigger));
        runSkillsFor(trigger, entity, definition, state, target);
    }

    public Optional<ActiveMobState> getState(UUID entityId) {
        return Optional.ofNullable(activeMobs.get(entityId));
    }

    /**
     * Auto-sanado barato del passenger de reskin — para llamar desde el tick
     * periódico de IA. Resuelve la skin ya sorteada al spawnear (persistida
     * en el PDC de la entidad) en vez de volver a sortear — así el
     * auto-sanado nunca le cambia la apariencia a un mob ya vivo.
     */
    public void ensureReskinAttached(LivingEntity entity, MobDefinition definition) {

        EntityReskin reskin = resolveActiveReskin(entity, definition.model());
        EntityReskinService.ensureAttached(plugin, entity, reskin);
        ActiveMobState state = activeMobs.get(entity.getUniqueId());
        if (state != null && state.buried()) {
            return;
        }
        ModelsIntegration.ensureAttached(entity, modelOf(definition, state), entity.customName());
    }

    private static String modelOf(MobDefinition definition, ActiveMobState state) {
        String own = definition.model().modelEngineId();
        return state == null ? own
                : PhaseEffects.model(own, definition.phases(), state.phaseIndex(), ModelsIntegration::canShow);
    }

    /** El cuerpo de la fase: su modelo y las partes que pierde. */
    void changeBody(LivingEntity entity, MobDefinition definition, ActiveMobState state, String before) {
        PhaseEffects.reached(definition.phases().stream().map(MobPhase::healthThresholdPercent).toList(),
                state.phaseIndex()).forEach(index -> state.shed().addAll(definition.phases().get(index).dropParts()));
        String model = modelOf(definition, state);
        if (!state.buried() && !java.util.Objects.equals(before, model)) {
            ModelsIntegration.remove(entity);
            ModelsIntegration.ensureAttached(entity, model, entity.customName());
        }
    }

    private EntityReskin resolveActiveReskin(LivingEntity entity, MobModel model) {

        String skinId = instanceService.getSkinId(entity).orElse(null);

        if (skinId == null) {
            return EntityReskin.NONE;
        }

        return model.skins().stream()
                .filter(skin -> skin.id().equals(skinId))
                .findFirst()
                .map(MobSkin::reskin)
                .orElse(EntityReskin.NONE);
    }

    private MobSkin rollSkin(List<MobSkin> skins) {

        double totalWeight = skins.stream().mapToDouble(MobSkin::weight).sum();
        double roll = ThreadLocalRandom.current().nextDouble(totalWeight);
        double cumulative = 0;

        for (MobSkin skin : skins) {
            cumulative += skin.weight();
            if (roll < cumulative) {
                return skin;
            }
        }

        return skins.get(skins.size() - 1);
    }

    // ============ Spawn ============

    public Optional<LivingEntity> spawnMob(MobDefinition definition, Location location) {

        EntityType type;
        try {
            type = EntityType.valueOf(definition.model().baseEntityType());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }

        if (!(location.getWorld().spawnEntity(location, type) instanceof LivingEntity entity)) {
            return Optional.empty();
        }

        Originals.alone(entity);
        return Optional.of(adopt(entity, definition, true));
    }

    /**
     * Convierte una entidad que ya existe en el mob de {@code definition}
     * (M03/M04): la sustitución natural transforma la misma criatura en vez
     * de cancelarla y crear otra, así conserva el tope y la desaparición
     * vanilla. Con {@code showName=false} no se pone nombre: el nombre sale
     * en la barra de vida.
     */
    public LivingEntity adopt(LivingEntity entity, MobDefinition definition, boolean showName) {

        Originals.demoteLeader(entity);
        instanceService.setDefinitionId(entity, definition.id());
        instanceService.setPhaseIndex(entity, -1);

        applyModel(entity, definition, showName);
        applyStats(entity, definition);
        applyEquipment(entity, definition);

        ActiveMobState state = newState(entity.getUniqueId(), definition);

        if (definition.bossBar().enabled()) {
            createBossBar(entity, definition);
        }

        actionRegistry.executeAll(definition.actionsFor(MobTrigger.SPAWN),
                new MobActionContext(entity, definition, null));
        say(entity, Dialogues.lines(definition, MobTrigger.SPAWN));

        Bukkit.getPluginManager().callEvent(new MobSpawnEvent(entity, definition));

        return entity;
    }

    private void applyModel(LivingEntity entity, MobDefinition definition, boolean showName) {

        var model = definition.model();

        entity.setGlowing(model.glow());
        entity.setInvisible(model.invisible());

        AttributeInstance scaleAttribute = entity.getAttribute(Attribute.SCALE);
        if (scaleAttribute != null) {
            scaleAttribute.setBaseValue(model.scale());
        }

        TextColor baseColor = definition.nameColor() != null
                ? parseNameColor(definition.nameColor())
                : rarityResolver.resolveColor(definition.rarityId());

        Component nameComponent = Component.text().color(baseColor)
                .append(ComponentUtils.parse(definition.displayName()))
                .build();

        Component shownName = showName ? nameComponent : null;
        if (showName) {
            entity.customName(nameComponent);
            entity.setCustomNameVisible(true);
        }

        // Dentro de un CreatureSpawnEvent la entidad aún no está en el mundo:
        // pasajeros de reskin y modelo se ponen al tick siguiente.
        if (entity.isValid()) {
            applyRandomSkin(entity, model);
            ModelsIntegration.ensureAttached(entity, model.modelEngineId(), shownName);
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (entity.isValid()) {
                    applyRandomSkin(entity, model);
                    ModelsIntegration.ensureAttached(entity, model.modelEngineId(), shownName);
                }
            });
        }
    }

    private void applyRandomSkin(LivingEntity entity, MobModel model) {

        if (model.skins().isEmpty()) {
            EntityReskinService.apply(plugin, entity, EntityReskin.NONE);
            return;
        }

        MobSkin chosen = rollSkin(model.skins());
        instanceService.setSkinId(entity, chosen.id());
        EntityReskinService.apply(plugin, entity, chosen.reskin());
    }

    private TextColor parseNameColor(String raw) {

        TextColor named = NamedTextColor.NAMES.value(raw.trim().toLowerCase(Locale.ROOT));
        if (named != null) {
            return named;
        }

        TextColor hex = TextColor.fromHexString(raw.trim());
        return hex != null ? hex : NamedTextColor.WHITE;
    }

    private void applyStats(LivingEntity entity, MobDefinition definition) {

        applyAttribute(entity, Attribute.MAX_HEALTH, definition.stat("health") > 0
                ? definition.stat("health") : entity.getAttribute(Attribute.MAX_HEALTH).getBaseValue());
        entity.setHealth(entity.getAttribute(Attribute.MAX_HEALTH).getValue());

        if (definition.stat("speed") > 0) {
            applyAttribute(entity, Attribute.MOVEMENT_SPEED, definition.stat("speed") / 100.0);
        }
        if (definition.stat("armor") > 0) {
            applyAttribute(entity, Attribute.ARMOR, definition.stat("armor"));
        }
        if (definition.stat("knockback_resistance") > 0) {
            applyAttribute(entity, Attribute.KNOCKBACK_RESISTANCE,
                    Math.min(1.0, definition.stat("knockback_resistance") / 100.0));
        }
    }

    private void applyAttribute(LivingEntity entity, Attribute attribute, double value) {

        AttributeInstance instance = entity.getAttribute(attribute);

        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private void applyEquipment(LivingEntity entity, MobDefinition definition) {

        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }

        // Un bloque en la cabeza y unos élitros solo son adorno, y el cliente los dibuja aunque el modelo tape al mob.
        boolean modeled = ModelsIntegration.canShow(definition.model().modelEngineId());

        for (var entry : definition.model().equipment().entrySet()) {

            org.bukkit.inventory.ItemStack item = resolveEquipmentItem(entry.getValue());
            if (item == null || modeled
                    && (item.getType().isBlock() || item.getType() == org.bukkit.Material.ELYTRA)) {
                continue;
            }

            switch (entry.getKey().toUpperCase(Locale.ROOT)) {
                case "HAND", "MAIN_HAND" -> equipment.setItemInMainHand(item);
                case "OFFHAND", "OFF_HAND" -> equipment.setItemInOffHand(item);
                case "HEAD" -> equipment.setHelmet(item);
                case "CHEST" -> equipment.setChestplate(item);
                case "LEGS" -> equipment.setLeggings(item);
                case "FEET" -> equipment.setBoots(item);
                default -> {
                }
            }
        }
    }

    private org.bukkit.inventory.ItemStack resolveEquipmentItem(String reference) {

        if (ItemsIntegration.isAvailable()) {
            var resolved = ItemsIntegration.resolveItemStack(reference);
            if (resolved != null) {
                return resolved;
            }
        }

        try {
            return new org.bukkit.inventory.ItemStack(
                    org.bukkit.Material.valueOf(reference.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ============ Daño / Fases ============

    public double applyResistancesAndWeaknesses(MobDefinition definition, double rawDamage,
            org.bukkit.event.entity.EntityDamageEvent.DamageCause cause, LivingEntity attacker) {

        double damage = rawDamage;

        Double resistance = definition.resistances().get(mapCauseToElement(cause));
        if (resistance != null) {
            damage *= (1 - Math.min(1.0, resistance / 100.0));
        }

        for (var weakness : definition.weaknesses()) {
            if (weakness.type() == com.sack.rpgroll.mobs.core.MobWeaknessType.ELEMENT
                    && weakness.key().equalsIgnoreCase(mapCauseToElement(cause))) {
                damage *= (1 + weakness.extraDamagePercent() / 100.0);
            }
        }

        double defense = definition.stat("defense") + definition.stat("resistance");
        if (defense > 0) {
            damage = Math.max(0, damage - defense);
        }

        return damage;
    }

    /** Elemento de una causa de daño, la misma tabla para mobs y variantes. */
    public static String mapCauseToElement(org.bukkit.event.entity.EntityDamageEvent.DamageCause cause) {

        if (cause == null) {
            return "";
        }

        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA -> "fire";
            case DROWNING -> "water";
            case FREEZE -> "ice";
            case LIGHTNING -> "electric";
            case POISON -> "poison";
            case WITHER -> "dark";
            case MAGIC -> "magic";
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> "explosion";
            case PROJECTILE -> "arrow";
            default -> cause.name().toLowerCase(Locale.ROOT);
        };
    }

    public void recordDamageContribution(UUID entityId, Player attacker, double amount) {
        getState(entityId).ifPresent(state -> state.addDamageContribution(attacker.getUniqueId(), amount));
    }

    /** Tirada de esquive del mob-víctima: true si el ataque entrante debe anularse por completo. */
    public boolean rollDodge(MobDefinition definition) {
        double dodge = definition.stat("dodge");
        return dodge > 0 && Math.random() * 100 < dodge;
    }

    /** Como {@link #rollAttackDamage(MobDefinition)} pero con el multiplicador de daño de la fase actual. */
    public double rollAttackDamage(MobDefinition definition, ActiveMobState state) {
        return rollAttackDamage(definition) * (state == null ? 1.0 : state.statMultiplier("damage"));
    }

    /** Daño del propio ataque del mob, tras aplicar su accuracy (chance de fallar) y critical. */
    public double rollAttackDamage(MobDefinition definition) {

        double accuracy = definition.stat("accuracy");
        if (accuracy > 0 && Math.random() * 100 >= accuracy) {
            return 0;
        }

        double damage = definition.stat("damage");

        double criticalChance = definition.stat("critical_chance");
        if (criticalChance > 0 && Math.random() * 100 < criticalChance) {
            double criticalDamage = definition.stat("critical_damage");
            damage *= 1 + (criticalDamage > 0 ? criticalDamage / 100.0 : 0.5);
        }

        return damage;
    }

    public void handlePostDamage(LivingEntity entity, MobDefinition definition, LivingEntity attacker) {

        ActiveMobState state = activeMobs.get(entity.getUniqueId());
        if (state == null) {
            return;
        }

        actionRegistry.executeAll(definition.actionsFor(MobTrigger.DAMAGED),
                new MobActionContext(entity, definition, attacker));

        runSkillsFor(MobTrigger.DAMAGED, entity, definition, state, attacker);

        checkPhaseTransition(entity, definition, state, attacker);
        updateBossBar(entity, definition);
    }

    private void checkPhaseTransition(LivingEntity entity, MobDefinition definition, ActiveMobState state,
            LivingEntity attacker) {

        var maxHealthAttr = entity.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
        double healthPercent = maxHealth <= 0 ? 0 : (entity.getHealth() / maxHealth) * 100.0;

        Optional<MobPhase> phaseOpt = definition.phaseFor(healthPercent);
        if (phaseOpt.isEmpty()) {
            return;
        }

        // Rango = profundidad (umbral más bajo = más avanzada), así el orden del YAML no importa.
        List<MobPhase> byDepth = definition.phases().stream()
                .sorted(java.util.Comparator.comparingDouble(MobPhase::healthThresholdPercent).reversed())
                .toList();

        MobPhase phase = phaseOpt.get();
        int currentRank = state.phaseIndex() < 0 || state.phaseIndex() >= definition.phases().size()
                ? -1 : byDepth.indexOf(definition.phases().get(state.phaseIndex()));
        int candidateRank = byDepth.indexOf(phase);

        if (PhaseEffects.nextPhase(currentRank, candidateRank) == currentRank) {
            return;
        }

        int newIndex = definition.phases().indexOf(phase);
        String before = modelOf(definition, state);

        state.setPhaseIndex(newIndex);
        instanceService.setPhaseIndex(entity, newIndex);
        state.addSkills(phase.skills());
        state.enterPhase(phase);
        applyPhaseStats(entity, state, phase);
        changeBody(entity, definition, state, before);

        if (phase.bossBarTitle() != null || phase.bossBarColor() != null) {
            updateBossBarOverride(entity, phase);
        }

        say(entity, Dialogues.lines(definition, phase));

        actionRegistry.executeAll(definition.actionsFor(MobTrigger.PHASE_CHANGE),
                new MobActionContext(entity, definition, attacker));

        // Una vez por fase alcanzada (antes era cada 3 s sin umbral propio, M07).
        runSkillsFor(MobTrigger.HEALTH_THRESHOLD, entity, definition, state, attacker);
    }

    /** Pone los multiplicadores de la fase como modificadores {@code rpgroll-mobs:phase} (M01). */
    private void applyPhaseStats(LivingEntity entity, ActiveMobState state, MobPhase phase) {

        NamespacedKey key = new NamespacedKey(plugin, "phase");
        double healthRatio = entity.getHealth() / Math.max(1e-6, entity.getAttribute(Attribute.MAX_HEALTH) != null
                ? entity.getAttribute(Attribute.MAX_HEALTH).getValue() : 20.0);

        for (String name : PHASE_ATTRIBUTES) {
            AttributeInstance instance = entity.getAttribute(attribute(name));
            if (instance != null) {
                instance.removeModifier(key);
            }
        }

        PhaseEffects.attributeMultipliers(phase.statMultipliers()).forEach((name, multiplier) -> {
            AttributeInstance instance = entity.getAttribute(attribute(name));
            if (instance != null && multiplier != 1.0) {
                instance.addModifier(new AttributeModifier(key, multiplier - 1.0,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            }
        });

        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            entity.setHealth(Math.max(0.5, Math.min(maxHealth.getValue(), healthRatio * maxHealth.getValue())));
        }

        state.setStatMultipliers(Map.of("damage", PhaseEffects.damageMultiplier(phase.statMultipliers())));
    }

    private static final List<String> PHASE_ATTRIBUTES =
            List.of("MAX_HEALTH", "MOVEMENT_SPEED", "ARMOR", "KNOCKBACK_RESISTANCE");

    private static Attribute attribute(String name) {
        return switch (name) {
            case "MAX_HEALTH" -> Attribute.MAX_HEALTH;
            case "MOVEMENT_SPEED" -> Attribute.MOVEMENT_SPEED;
            case "ARMOR" -> Attribute.ARMOR;
            default -> Attribute.KNOCKBACK_RESISTANCE;
        };
    }

    private void say(LivingEntity entity, List<String> lines) {
        if (!lines.isEmpty()) {
            broadcastNearby(entity, lines.get(ThreadLocalRandom.current().nextInt(lines.size())));
        }
    }

    private void broadcastNearby(LivingEntity entity, String text) {

        Component message = Component.text().color(NamedTextColor.GOLD)
                .append(ComponentUtils.parse(text)).build();

        entity.getWorld().getPlayers().stream()
                .filter(player -> player.getLocation().distanceSquared(entity.getLocation()) <= 40 * 40)
                .forEach(player -> player.sendMessage(message));
    }

    // ============ Skills / Triggers ============

    public void runSkillsFor(MobTrigger trigger, LivingEntity entity, MobDefinition definition, ActiveMobState state,
            LivingEntity target) {

        for (MobSkill skill : List.copyOf(state.activeSkills())) {

            if (skill.trigger() != trigger) {
                continue;
            }

            if (state.isSkillOnCooldown(skill.id(), skill.cooldownMillis())) {
                continue;
            }

            if (Math.random() * 100 >= skill.chance()) {
                continue;
            }

            if (!conditionEvaluator.evaluateAll(skill.conditions(), new MobConditionContext(entity, target))) {
                continue;
            }

            actionRegistry.executeAll(skill.actions(), new MobActionContext(entity, definition, target));
            state.markSkillUsed(skill.id());
        }
    }

    // ============ Muerte / Loot ============

    public void onMobDeath(LivingEntity entity, MobDefinition definition, Player killer) {

        ActiveMobState state = activeMobs.remove(entity.getUniqueId());
        EntityReskinService.remove(entity);
        ModelsIntegration.removeWithDeath(entity);

        actionRegistry.executeAll(definition.actionsFor(MobTrigger.DEATH),
                new MobActionContext(entity, definition, killer));
        say(entity, Dialogues.lines(definition, MobTrigger.DEATH));

        if (state != null) {
            rollLoot(definition, state, killer);
        } else if (killer != null) {
            rollLoot(definition, new ActiveMobState(entity.getUniqueId(), definition.id(), List.of()), killer);
        }

        removeBossBar(entity.getUniqueId());
        Bukkit.getPluginManager().callEvent(new MobDeathEvent(entity, definition, killer));
    }

    private void rollLoot(MobDefinition definition, ActiveMobState state, Player killer) {

        if (definition.loot().isEmpty()) {
            return;
        }

        for (MobLootEntry entry : definition.loot()) {

            for (UUID playerId : LootShare.receivers(entry.scope(), state, killer == null ? null : killer.getUniqueId(),
                    ThreadLocalRandom.current()::nextInt)) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null) {
                    whenAlive(player, () -> grantLoot(entry, player.getUniqueId()));
                }
            }
        }
    }

    /** Lo que recibe un muerto se pierde al reaparecer: se le da entonces. */
    private void whenAlive(Player player, Runnable reward) {
        if (player.isDead()) {
            rewards.computeIfAbsent(player.getUniqueId(), id -> new java.util.ArrayList<>()).add(reward);
        } else {
            reward.run();
        }
    }

    /** Ya ha reaparecido. */
    public void deliver(UUID player) {
        List<Runnable> waiting = rewards.remove(player);
        if (waiting != null) {
            waiting.forEach(Runnable::run);
        }
    }

    private void grantLoot(MobLootEntry entry, UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            grantLoot(entry, player);
        }
    }

    private void grantLoot(MobLootEntry entry, Player player) {

        if (Math.random() * 100 >= entry.chance()) {
            return;
        }

        int amount = entry.amountMin() == entry.amountMax()
                ? entry.amountMin()
                : entry.amountMin() + (int) (Math.random() * (entry.amountMax() - entry.amountMin() + 1));

        switch (entry.type()) {
            case ITEM -> ItemsIntegration.giveItem(player, entry.reference(), amount);
            case MONEY -> MoneyIntegration.give(player, amount, lang);
            case EXPERIENCE -> player.giveExp(amount);
            case COMMAND -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    entry.reference().replace("{player}", player.getName()));
            case QUEST -> QuestsIntegration.startQuest(player, entry.reference());
        }
    }

    private com.sack.rpgroll.common.lang.LangManager lang;

    public void lang(com.sack.rpgroll.common.lang.LangManager lang) {
        this.lang = lang;
    }

    // ============ BossBar ============

    private void createBossBar(LivingEntity entity, MobDefinition definition) {

        var def = definition.bossBar();
        Component title = ComponentUtils.parse(def.title() != null ? def.title() : definition.displayName());

        BossBar bossBar = BossBar.bossBar(title, 1.0f, parseColor(def.color()), parseStyle(def.style()));
        bossBars.put(entity.getUniqueId(), bossBar);
    }

    /** La barra al día, solo para {@code viewers}. */
    public void refreshBar(LivingEntity entity, java.util.Collection<Player> viewers) {

        BossBar bossBar = bossBars.get(entity.getUniqueId());
        if (bossBar == null) {
            return;
        }
        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        bossBar.progress((float) Math.clamp(entity.getHealth() / (maxHealth == null ? 20 : maxHealth.getValue()), 0, 1));
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (viewers.contains(player)) {
                player.showBossBar(bossBar);
            } else {
                player.hideBossBar(bossBar);
            }
        }
    }

    /** Se va sin morir: ni botín, ni frase, ni barra. */
    public void forget(LivingEntity entity) {
        activeMobs.remove(entity.getUniqueId());
        EntityReskinService.remove(entity);
        ModelsIntegration.remove(entity);
        removeBossBar(entity.getUniqueId());
    }

    private void updateBossBar(LivingEntity entity, MobDefinition definition) {

        java.util.Collection<Player> fighters = arenaPlayers(entity);
        if (fighters != null) {
            refreshBar(entity, fighters);
            return;
        }

        BossBar bossBar = bossBars.get(entity.getUniqueId());
        if (bossBar == null) {
            return;
        }

        var maxHealthAttr = entity.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
        float progress = maxHealth <= 0 ? 0 : (float) Math.max(0, Math.min(1.0, entity.getHealth() / maxHealth));

        bossBar.progress(progress);

        for (Player player : entity.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(entity.getLocation()) <= 50 * 50) {
                player.showBossBar(bossBar);
            } else {
                player.hideBossBar(bossBar);
            }
        }
    }

    private void updateBossBarOverride(LivingEntity entity, MobPhase phase) {

        BossBar bossBar = bossBars.get(entity.getUniqueId());
        if (bossBar == null) {
            return;
        }

        if (phase.bossBarColor() != null) {
            bossBar.color(parseColor(phase.bossBarColor()));
        }
        if (phase.bossBarTitle() != null) {
            bossBar.name(ComponentUtils.parse(phase.bossBarTitle()));
        }
    }

    private void removeBossBar(UUID entityId) {

        BossBar bossBar = bossBars.remove(entityId);

        if (bossBar != null) {
            Bukkit.getOnlinePlayers().forEach(player -> player.hideBossBar(bossBar));
        }
    }

    private BossBar.Color parseColor(String raw) {
        try {
            return BossBar.Color.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BossBar.Color.RED;
        }
    }

    private BossBar.Overlay parseStyle(String raw) {
        try {
            return BossBar.Overlay.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BossBar.Overlay.PROGRESS;
        }
    }

}
