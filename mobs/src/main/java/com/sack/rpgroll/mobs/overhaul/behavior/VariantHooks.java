package com.sack.rpgroll.mobs.overhaul.behavior;

import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EntityEquipment;
import java.util.Arrays;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.mobs.condition.MobConditionContext;
import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.core.MobWeakness;
import com.sack.rpgroll.mobs.core.MobWeaknessType;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.integration.ItemsIntegration;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.integration.MoneyIntegration;
import com.sack.rpgroll.mobs.integration.QuestsIntegration;
import com.sack.rpgroll.mobs.overhaul.action.ExplosionScope;
import com.sack.rpgroll.mobs.overhaul.loot.LootRoll;
import com.sack.rpgroll.mobs.overhaul.loot.LootTable;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Bukkit;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntitySpellCastEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Habilidades de variante disparadas por eventos de Bukkit (no por una
 * tarea por criatura): golpear, recibir daño, explotar, disparar, morir y
 * fijar a un jugador. También resistencias/debilidades y el botín propio.
 */
public final class VariantHooks implements Listener {

    private final VariantRuntime runtime;
    private final BehaviorManager behaviors;
    private final LootTableManager lootTables;
    private final ActionRegistry actions;
    private final MobConditionEvaluator conditions;
    private final LangManager lang;
    private final Map<UUID, VariantState> states = new HashMap<>();
    private final Set<UUID> engaged = new HashSet<>();

    /** Rasgos (Task 11): reacciones a daño y explosión que no son habilidades. */
    private TraitReactions traits = TraitReactions.NONE;

    public VariantHooks(VariantRuntime runtime, BehaviorManager behaviors, LootTableManager lootTables,
            ActionRegistry actions, MobConditionEvaluator conditions, LangManager lang) {
        this.runtime = runtime;
        this.behaviors = behaviors;
        this.lootTables = lootTables;
        this.actions = actions;
        this.conditions = conditions;
        this.lang = lang;
    }

    public void traits(TraitReactions traits) {
        this.traits = traits;
    }

    /** Nombre visible de la variante (lang {@code overhaul.variant.<id>.name}, si no su display-name). */
    public String displayName(VariantDefinition variant) {
        String key = "overhaul.variant." + variant.id() + ".name";
        String translated = lang == null ? key : lang.raw(key);
        return translated.equals(key) ? variant.displayName() : translated;
    }

    /** Habilidades de la variante: las propias y las de cada {@code ability} de {@code behaviors/}. */
    public List<MobSkill> skillsOf(VariantDefinition variant) {
        List<MobSkill> skills = new ArrayList<>(variant.skills());
        for (String ability : variant.abilities()) {
            behaviors.get(ability).ifPresent(behavior -> skills.addAll(behavior.skills()));
        }
        return skills;
    }

    public boolean hasTrigger(VariantDefinition variant, MobTrigger trigger) {
        return skillsOf(variant).stream().anyMatch(skill -> skill.trigger() == trigger);
    }

    public void run(MobTrigger trigger, LivingEntity entity, VariantDefinition variant, LivingEntity target) {
        run(trigger, entity, variant, target, "");
    }

    /** @param scope va delante del id en las esperas: la misma habilidad en la variante y en una élite no las comparte */
    public void run(MobTrigger trigger, LivingEntity entity, VariantDefinition variant, LivingEntity target,
            String scope) {

        long now = System.currentTimeMillis();
        VariantState state = state(entity);
        String name = displayName(variant);

        for (MobSkill skill : skillsOf(variant)) {

            String id = scope + skill.id();
            if (skill.trigger() != trigger || state.onCooldown(id, skill.cooldownMillis(), now)) {
                continue;
            }
            if (ThreadLocalRandom.current().nextDouble(100) >= skill.chance()) {
                continue;
            }
            if (!conditions.evaluateAll(skill.conditions(), new MobConditionContext(entity, target))) {
                continue;
            }

            if (!state.begin(id)) {
                continue;
            }
            try {
                state.markUsed(id, now);
                actions.executeAll(skill.actions(), new MobActionContext(entity, null, target, name));
            } finally {
                state.end(id);
            }
        }
    }

    /** Variantes que persiguen a un jugador ahora mismo. */
    Set<UUID> engaged() {
        return engaged;
    }

    /** Desde ahora va entre las primeras del ticker, hasta que deje de perseguir. */
    public void engage(LivingEntity entity) {
        engaged.add(entity.getUniqueId());
    }

    VariantState state(LivingEntity entity) {
        return states.computeIfAbsent(entity.getUniqueId(), id -> new VariantState());
    }

    // ============ Eventos ============

    @EventHandler(priority = EventPriority.MONITOR)
    public void onExplode(EntityExplodeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        Optional<VariantDefinition> variant = runtime.variantOf(entity);
        if (variant.isEmpty()) {
            return;
        }

        ExplosionScope.run(ExplosionScope.allowsBlocks(event.blockList().size(), event.isCancelled(),
                variant.get().breaksNoBlocks()), () -> {
            traits.onExplode(entity, variant.get(), event);
            run(MobTrigger.EXPLODE, entity, variant.get(), null);
        });
    }

    /**
     * Con {@code mobGriefing} apagado el servidor no lanza
     * {@link EntityExplodeEvent}: las habilidades de explosión salen aquí, sin
     * tocar bloques.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrimed(ExplosionPrimeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)
                || ExplosionScope.griefing(entity.getWorld())) {
            return;
        }

        runtime.variantOf(entity).ifPresent(variant -> ExplosionScope.run(false,
                () -> run(MobTrigger.EXPLODE, entity, variant, null)));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }

        runtime.variantOf(victim).ifPresent(variant -> {
            double damage = resisted(variant, event.getDamage(), MobEngine.mapCauseToElement(event.getCause()));
            event.setDamage(damage);
            traits.onDamaged(victim, variant, event);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {

        LivingEntity attacker = attacker(event.getDamager());

        if (attacker != null && event.getEntity() instanceof LivingEntity victim) {
            runtime.variantOf(attacker).ifPresent(variant -> {
                run(MobTrigger.ATTACK, attacker, variant, victim);
                // Los proyectiles y los colmillos ya animaron al salir.
                if (event.getDamager() == attacker) {
                    ModelsIntegration.playAttack(attacker, variant.rules().animation("attack"));
                }
            });
        }

        if (event.getEntity() instanceof LivingEntity victim) {
            runtime.variantOf(victim).ifPresent(variant -> run(MobTrigger.DAMAGED, victim, variant, attacker));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        release(MobTrigger.SHOOT, event.getEntity());
    }

    private void release(MobTrigger trigger, LivingEntity mob) {
        runtime.variantOf(mob).ifPresent(variant -> {
            run(trigger, mob, variant, mob instanceof org.bukkit.entity.Mob m ? m.getTarget() : null);
            ModelsIntegration.playAttack(mob, variant.rules().animation("attack"));
        });
    }

    /** Lo que sale sin arco: bolas de fuego, balas de shulker, tridentes, pociones. Las flechas, en {@link #onShoot}. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof Arrow) && projectile.getShooter() instanceof LivingEntity shooter
                && !projectile.getScoreboardTags().contains(ScriptedDamage.PROJECTILE_TAG)) {
            release(MobTrigger.SHOOT, shooter);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCast(EntitySpellCastEvent event) {
        release(MobTrigger.CAST, event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        if (!(event.getTarget() instanceof Player player)) {
            engaged.remove(entity.getUniqueId());
            return;
        }
        runtime.variantOf(entity).ifPresent(variant -> {
            engaged.add(entity.getUniqueId());
            run(MobTrigger.PLAYER_ENTER_RANGE, entity, variant, player);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {

        LivingEntity entity = event.getEntity();
        Optional<VariantDefinition> variant = runtime.variantOf(entity);
        if (variant.isEmpty()) {
            return;
        }

        Player killer = entity.getKiller();
        run(MobTrigger.DEATH, entity, variant.get(), killer);
        dropLoot(event, variant.get(), killer);
        states.remove(entity.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        engaged.remove(event.getEntity().getUniqueId());
        if (event.getEntity().isDead()) {
            states.remove(event.getEntity().getUniqueId());
        }
    }

    // ============ Daño ============

    /** Resistencias en % (0-100) y debilidades de elemento, con la tabla de elementos del motor. */
    public static double resisted(VariantDefinition variant, double damage, String element) {

        double result = damage;

        Double resistance = variant.resistances().get(element);
        if (resistance != null) {
            result *= 1 - Math.min(1.0, resistance / 100.0);
        }

        for (MobWeakness weakness : variant.weaknesses()) {
            if (weakness.type() == MobWeaknessType.ELEMENT && weakness.key().equalsIgnoreCase(element)) {
                result *= 1 + weakness.extraDamagePercent() / 100.0;
            }
        }

        return Math.max(0, result);
    }

    /** Quien está detrás del golpe: él, quien disparó o quien sacó los colmillos. */
    public static LivingEntity attacker(Entity damager) {
        if (damager instanceof LivingEntity living) {
            return living;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }
        if (damager instanceof EvokerFangs fangs) {
            return fangs.getOwner();
        }
        return null;
    }

    // ============ Botín ============

    /** Material vanilla con el nombre del material del overhaul, si Items no lo tiene. */
    private ItemStack fallbackItem(String reference, String material) {

        if (material == null) {
            return null;
        }
        org.bukkit.Material type = org.bukkit.Material.matchMaterial(material);
        if (type == null || !type.isItem()) {
            return null;
        }

        ItemStack item = new ItemStack(type);
        String key = "overhaul.material." + reference + ".name";
        if (lang != null && !lang.raw(key).equals(key)) {
            item.editMeta(meta -> meta.itemName(lang.component(key)));
        }
        return item;
    }

    /** A una original se le quita el equipo al nacer: lo que lleve lo recogió, y puede ser de un jugador. */
    private static boolean holds(LivingEntity entity, ItemStack drop) {
        EntityEquipment equipment = entity.getEquipment();
        return equipment != null && Arrays.stream(EquipmentSlot.values()).filter(entity::canUseEquipmentSlot)
                .map(equipment::getItem).anyMatch(held -> held != null && held.isSimilar(drop));
    }

    private void dropLoot(EntityDeathEvent event, VariantDefinition variant, Player killer) {

        // Nunca el de su base: ni sin tabla, ni si no la mató un jugador.
        if (variant.original() && variant.replaceVanillaLoot()) {
            event.getDrops().removeIf(drop -> !holds(event.getEntity(), drop));
        }

        if (variant.lootTable() == null) {
            return;
        }

        Optional<LootTable> table = lootTables.get(variant.lootTable());
        if (table.isEmpty()) {
            return;
        }

        LivingEntity entity = event.getEntity();
        SpawnReason origin = entity.getEntitySpawnReason();
        boolean fromSpawner = origin == SpawnReason.SPAWNER || origin == SpawnReason.TRIAL_SPAWNER;

        if ((table.get().requirePlayerKill() && killer == null) || (fromSpawner && !table.get().allowSpawner())) {
            return;
        }

        if (variant.replaceVanillaLoot() && !variant.original()) {
            event.getDrops().clear();
        }
        grant(event, table.get(), killer);
    }

    /** Una tirada de la tabla: objetos y experiencia al suelo; lo demás, a {@code killer} si lo hay. */
    public void grant(EntityDeathEvent event, LootTable table, Player killer) {

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (LootRoll.Rolled rolled : LootRoll.roll(table, random::nextDouble,
                (min, max) -> min >= max ? min : random.nextInt(min, max + 1))) {

            String reference = rolled.entry().reference();
            int amount = rolled.amount();

            switch (rolled.entry().type()) {
                case ITEM -> {
                    ItemStack item = ItemsIntegration.resolveItemStack(reference);
                    if (item == null) {
                        item = fallbackItem(reference, table.fallbacks().get(reference));
                    }
                    if (item != null) {
                        item.setAmount(amount);
                        event.getDrops().add(item);
                    }
                }
                case EXPERIENCE -> event.setDroppedExp(event.getDroppedExp() + amount);
                case MONEY -> {
                    if (killer != null) {
                        MoneyIntegration.give(killer, amount, lang);
                    }
                }
                case COMMAND -> {
                    if (killer != null) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), reference.replace("{player}",
                                killer.getName()));
                    }
                }
                case QUEST -> {
                    if (killer != null) {
                        QuestsIntegration.startQuest(killer, reference);
                    }
                }
            }
        }
    }

}
