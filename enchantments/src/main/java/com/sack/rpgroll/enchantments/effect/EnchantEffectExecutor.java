package com.sack.rpgroll.enchantments.effect;

import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.integration.VaultEconomy;
import com.sack.rpgroll.enchantments.condition.ConditionContext;
import com.sack.rpgroll.enchantments.condition.ConditionEvaluator;
import com.sack.rpgroll.enchantments.condition.Formula;
import com.sack.rpgroll.enchantments.core.EnchantEffect;
import com.sack.rpgroll.enchantments.core.EnchantEffectType;

import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ejecuta la lista de efectos de un encantamiento una vez que su trigger,
 * probabilidad y condiciones se cumplieron. Los valores numéricos de cada
 * efecto pueden ser literales o placeholders "{clave}" que se resuelven
 * contra el bloque de datos del nivel actual (levels.&lt;n&gt;.&lt;clave&gt; del YAML).
 */
public class EnchantEffectExecutor {

    private static final double DEFAULT_PICKUP_RADIUS = 6.0;

    /** Tope de criaturas por efecto de área: una granja llena no puede costar un tirón. */
    private static final int MAX_RECEIVERS = 24;

    private final Plugin plugin;
    private final BlockEffects blockEffects;
    private final AutoSmelt autoSmelt = new AutoSmelt();
    private final GearEffects gearEffects = new GearEffects();
    private final ConditionEvaluator conditionEvaluator;
    private final CombatEffects combatEffects;
    private final ProjectileEffects projectileEffects;
    private final LootEffects lootEffects = new LootEffects();
    private final AttributeEffects attributeEffects;

    public EnchantEffectExecutor(Plugin plugin, ConditionEvaluator conditionEvaluator) {
        this.plugin = plugin;
        this.conditionEvaluator = conditionEvaluator;
        this.combatEffects = new CombatEffects(plugin, this);
        this.projectileEffects = new ProjectileEffects(plugin, combatEffects);
        this.attributeEffects = new AttributeEffects(plugin);
        this.blockEffects = new BlockEffects(plugin);
    }

    /** Listener que convierte los drops marcados por AUTO_SMELT; hay que registrarlo. */
    public AutoSmelt autoSmelt() {
        return autoSmelt;
    }

    public CombatEffects combat() {
        return combatEffects;
    }

    public AttributeEffects attributes() {
        return attributeEffects;
    }

    // ------------------------------------------------------------------ anidamiento

    /** Cuántos encantamientos hay ejecutándose ahora mismo por jugador. */
    private final Map<UUID, Integer> running = new HashMap<>();
    private final List<Runnable> last = new ArrayList<>();

    /** Profundidad: 0 si ningún encantamiento del jugador está actuando ahora. */
    public int depth(Player player) {
        return running.getOrDefault(player.getUniqueId(), 0);
    }

    /**
     * Ejecuta algo como obra de un encantamiento del jugador. El daño que haga lanza sus propios
     * eventos, y sin esta marca volvería a disparar los mismos encantamientos una y otra vez.
     */
    public void guarded(Player player, Runnable action) {

        UUID id = player.getUniqueId();
        running.merge(id, 1, Integer::sum);

        try {
            action.run();
        } finally {
            running.computeIfPresent(id, (key, depth) -> depth <= 1 ? null : depth - 1);
        }
    }

    /** Lo que tiene que ir detrás de todos los encantamientos del evento (recoger el botín ya multiplicado). */
    public void flush() {
        List<Runnable> pending = List.copyOf(last);
        last.clear();
        pending.forEach(Runnable::run);
    }

    public void execute(List<EnchantEffect> effects, EffectContext context) {
        guarded(context.player(), () -> {
            for (EnchantEffect effect : effects) {
                schedule(effect, context);
            }
        });
    }

    /**
     * Los parámetros que admite cualquier efecto: {@code chance} (en %), {@code conditions},
     * {@code delay} (ticks), {@code repeat} (veces) e {@code interval} (ticks entre repeticiones).
     */
    private void schedule(EnchantEffect effect, EffectContext context) {

        // En REFLECT, "chance" es suyo desde siempre y lo tira él.
        if (effect.type() != EnchantEffectType.REFLECT
                && ThreadLocalRandom.current().nextDouble(100) >= resolveDouble(effect, context, "chance", 100)) {
            return;
        }

        String conditions = effect.param("conditions", "");

        if (!conditions.isBlank() && !conditionEvaluator.evaluate(conditions, context.conditions())) {
            return;
        }

        int delay = (int) resolveDouble(effect, context, "delay", 0);
        int repeat = Math.min(100, (int) resolveDouble(effect, context, "repeat", 1));
        int interval = Math.max(1, (int) resolveDouble(effect, context, "interval", 20));

        for (int i = 0; i < repeat; i++) {

            long wait = Math.max(0, delay) + (long) i * interval;

            if (wait == 0) {
                executeOne(effect, context);
                continue;
            }

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (context.player().isOnline() && !context.player().isDead()
                        && (context.target() == null || context.target().isValid())) {
                    guarded(context.player(), () -> executeOne(effect, context));
                }
            }, wait);
        }
    }

    // ------------------------------------------------------------------ a quién

    /**
     * {@code apply-to}: self, target, nearby (criaturas), nearby_monsters, nearby_players o nearby_all,
     * estos en {@code radius} bloques alrededor del objetivo (o del jugador, si no hay). Nunca incluyen
     * al propio jugador, a sus mascotas ni a lo que invocó.
     */
    private List<LivingEntity> receivers(EnchantEffect effect, EffectContext context, String fallback) {

        String who = effect.param("apply-to", fallback).toLowerCase(Locale.ROOT);

        if (who.equals("self")) {
            return List.of(context.player());
        }

        if (!who.startsWith("nearby")) {
            return context.target() == null ? List.of() : List.of(context.target());
        }

        double radius = Math.min(32, resolveDouble(effect, context, "radius", 4));
        List<LivingEntity> found = new ArrayList<>();

        for (LivingEntity entity : targetLocation(context).getNearbyLivingEntities(radius)) {

            boolean wanted = switch (who) {
                case "nearby_monsters" -> entity instanceof Enemy;
                case "nearby_players" -> entity instanceof Player;
                case "nearby_all" -> true;
                default -> !(entity instanceof Player);
            };

            if (wanted && found.size() < MAX_RECEIVERS && combatEffects.isFairTarget(context.player(), entity)) {
                found.add(entity);
            }
        }

        return found;
    }

    private void executeOne(EnchantEffect effect, EffectContext context) {
        switch (effect.type()) {
            case DAMAGE -> executeDamage(effect, context);
            case HEAL -> executeHeal(effect, context);
            case LIGHTNING -> executeLightning(effect, context);
            case POTION -> executePotion(effect, context);
            case FIRE -> executeFire(effect, context);
            case EXPLOSION -> executeExplosion(effect, context);
            case TELEPORT -> executeTeleport(effect, context);
            case COMMAND -> executeCommand(effect, context);
            case MESSAGE -> executeMessage(effect, context);
            case PARTICLE -> executeParticle(effect, context);
            case PARTICLES -> executeParticles(effect, context);
            case SOUND -> executeSound(effect, context);
            case PICKUP_ITEMS -> executePickupItems(effect, context);
            case VEIN_MINE -> blockEffects.veinMine(context, (int) resolveDouble(effect, context, "max", 32));
            case TREE_FELL -> blockEffects.treeFell(context, (int) resolveDouble(effect, context, "max", 64),
                    Boolean.parseBoolean(effect.param("leaves", "true")));
            case AREA_MINE -> blockEffects.areaMine(context, (int) resolveDouble(effect, context, "radius", 1));
            case AUTO_SMELT -> autoSmelt.mark(context);
            case TILL_AREA -> blockEffects.tillArea(context, (int) resolveDouble(effect, context, "radius", 1),
                    Boolean.parseBoolean(effect.param("replant", "true")));
            case REPAIR -> gearEffects.repair(context, resolveDouble(effect, context, "ratio", 3),
                    resolveDouble(effect, context, "equipment", 0) > 0);
            case DAMAGE_BONUS -> gearEffects.damageBonus(context, resolveDouble(effect, context, "amount", 1),
                    resolveDouble(effect, context, "multiplier", 1));
            case KNOCKBACK -> receivers(effect, context, "target").forEach(e -> gearEffects.knockback(context.player(), e,
                    resolveDouble(effect, context, "strength", 0.8), resolveDouble(effect, context, "vertical", 0.3)));
            case REFLECT -> gearEffects.reflect(context, resolveDouble(effect, context, "speed", 1.6),
                    resolveDouble(effect, context, "chance", 100));
            case SHIELD_COOLDOWN -> gearEffects.shieldCooldown(context,
                    resolveDouble(effect, context, "factor", 0.5));

            case DAMAGE_REDUCTION -> combatEffects.reduce(context, resolveDouble(effect, context, "percent", 0),
                    resolveDouble(effect, context, "flat", 0));
            case LIFESTEAL -> combatEffects.lifesteal(context, resolveDouble(effect, context, "percent", 10),
                    resolveDouble(effect, context, "max", 1000));
            case THORNS -> combatEffects.thorns(context, resolveDouble(effect, context, "percent", 20),
                    resolveDouble(effect, context, "max", 1000));
            case BLEED -> receivers(effect, context, "target").forEach(e -> combatEffects.bleed(context.player(), e,
                    resolveDouble(effect, context, "amount", 1), (int) resolveDouble(effect, context, "times", 4),
                    (int) resolveDouble(effect, context, "every", 20)));
            case CHAIN -> combatEffects.chain(context, resolveDouble(effect, context, "amount", 3),
                    (int) resolveDouble(effect, context, "jumps", 3), resolveDouble(effect, context, "radius", 5),
                    resolveDouble(effect, context, "falloff", 0.8));
            case PULL -> receivers(effect, context, "target").forEach(e -> combatEffects.pull(context.player(), e,
                    resolveDouble(effect, context, "strength", 0.8)));
            case LAUNCH -> receivers(effect, context, "target").forEach(e ->
                    e.setVelocity(e.getVelocity().setY(resolveDouble(effect, context, "vertical", 0.8))));
            case DASH -> combatEffects.dash(context.player(), resolveDouble(effect, context, "strength", 1.2),
                    resolveDouble(effect, context, "vertical", 0.2));
            case FREEZE -> receivers(effect, context, "target").forEach(e -> e.setFreezeTicks(Math.max(
                    e.getFreezeTicks(), e.getMaxFreezeTicks() + (int) resolveDouble(effect, context, "ticks", 100))));
            case CLEANSE -> receivers(effect, context, "self").forEach(e -> combatEffects.cleanse(e,
                    effect.param("effects", "harmful")));
            case EXTINGUISH -> receivers(effect, context, "self").forEach(e -> e.setFireTicks(0));
            case SUMMON -> combatEffects.summon(context, targetLocation(context), effect.param("entity", "WOLF"),
                    (int) resolveDouble(effect, context, "count", 1),
                    (int) resolveDouble(effect, context, "duration", 200), effect.param("name", ""));
            case REVIVE -> combatEffects.revive(context, resolveDouble(effect, context, "health", 6));
            case CANCEL_EVENT -> {
                if (context.event() instanceof Cancellable cancellable) {
                    cancellable.setCancelled(true);
                }
            }

            case PROJECTILE_MODIFY -> projectileEffects.modify(context,
                    resolveDouble(effect, context, "speed", 1), resolveDouble(effect, context, "damage", 1),
                    (int) resolveDouble(effect, context, "pierce", 0),
                    Boolean.parseBoolean(effect.param("gravity", "true")),
                    Boolean.parseBoolean(effect.param("fire", "false")),
                    Boolean.parseBoolean(effect.param("glowing", "false")));
            case VOLLEY -> projectileEffects.volley(context, (int) resolveDouble(effect, context, "count", 2),
                    resolveDouble(effect, context, "spread", 10), resolveDouble(effect, context, "damage", 1));
            case HOMING -> projectileEffects.homing(context, resolveDouble(effect, context, "strength", 0.15),
                    resolveDouble(effect, context, "radius", 10));
            case SHOOT -> projectileEffects.shoot(context, effect.param("projectile", "ARROW"),
                    (int) resolveDouble(effect, context, "count", 1), resolveDouble(effect, context, "spread", 8),
                    resolveDouble(effect, context, "speed", 1.6), resolveDouble(effect, context, "damage", 2));

            case DROP_MULTIPLIER -> lootEffects.multiplyDrops(context,
                    resolveDouble(effect, context, "multiplier", 2));
            case DROP_ITEM -> lootEffects.dropItem(targetLocation(context), effect.param("material", ""),
                    (int) resolveDouble(effect, context, "amount", 1));
            case DROP_HEAD -> lootEffects.dropHead(context);
            case TELEKINESIS -> last.add(() -> lootEffects.telekinesis(context));
            case GIVE_EXP -> context.player().giveExp(Math.max(0,
                    (int) Math.round(resolveDouble(effect, context, "amount", 1))));
            case EXP_MULTIPLIER -> lootEffects.multiplyExp(context, resolveDouble(effect, context, "multiplier", 2));
            case MONEY -> VaultEconomy.tryDeposit(context.player(), resolveDouble(effect, context, "amount", 1));
            case GROW -> lootEffects.grow(context.player(), (int) resolveDouble(effect, context, "radius", 3),
                    (int) resolveDouble(effect, context, "count", 1));

            case FEED -> executeFeed(effect, context);
            case ATTRIBUTE -> attributeEffects.want(context.player(), effect.param("attribute", ""),
                    resolveDouble(effect, context, "amount", 0), effect.param("operation", "add"), context.source());
            case REPAIR_ITEM -> gearEffects.repairItem(context.item(),
                    (int) resolveDouble(effect, context, "amount", 1));
            case KEEP_ITEM -> lootEffects.keepItem(context);
            case ACTION_BAR -> context.player().sendActionBar(
                    ComponentUtils.parse(applyPlaceholders(effect.param("value", ""), context)));
            case TITLE -> context.player().showTitle(Title.title(
                    ComponentUtils.parse(applyPlaceholders(effect.param("value", ""), context)),
                    ComponentUtils.parse(applyPlaceholders(effect.param("subtitle", ""), context))));
        }
    }

    private void executeFeed(EnchantEffect effect, EffectContext context) {

        Player player = context.player();
        int food = Math.min(20, player.getFoodLevel() + (int) resolveDouble(effect, context, "amount", 1));

        player.setFoodLevel(Math.max(0, food));
        player.setSaturation((float) Math.min(player.getFoodLevel(),
                player.getSaturation() + resolveDouble(effect, context, "saturation", 0)));
    }

    private void executeDamage(EnchantEffect effect, EffectContext context) {

        double amount = resolveDouble(effect, context, "amount", 1.0);

        if (amount <= 0) {
            return;
        }

        // DAMAGE nunca hiere al portador: con "apply-to: self" va al objetivo, como siempre.
        List<LivingEntity> receivers = !"self".equalsIgnoreCase(effect.param("apply-to", "target"))
                ? receivers(effect, context, "target")
                : context.target() == null ? List.of() : List.of(context.target());

        receivers.forEach(entity -> entity.damage(amount, context.player()));
    }

    private void executeHeal(EnchantEffect effect, EffectContext context) {

        double amount = resolveDouble(effect, context, "amount", 1.0);

        if (amount > 0) {
            receivers(effect, context, "self").forEach(entity -> entity.heal(amount));
        }
    }

    private void executeLightning(EnchantEffect effect, EffectContext context) {

        Location location = targetLocation(context);
        boolean damaging = Boolean.parseBoolean(effect.param("damage", "false"));
        World world = location.getWorld();

        if (damaging) {
            world.strikeLightning(location);
        } else {
            world.strikeLightningEffect(location);
        }
    }

    private void executePotion(EnchantEffect effect, EffectContext context) {

        String rawName = effect.param("potion", "SPEED").toLowerCase(Locale.ROOT);
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(rawName));

        if (type == null) {
            plugin.getLogger().warning("✘ Tipo de poción inválido en efecto de encantamiento: " + rawName);
            return;
        }

        int duration = (int) resolveDouble(effect, context, "duration", 100);
        int amplifier = (int) resolveDouble(effect, context, "amplifier", 0);

        boolean ambient = Boolean.parseBoolean(effect.param("ambient", "false"));
        boolean particles = Boolean.parseBoolean(effect.param("particles", "true"));

        receivers(effect, context, "self").forEach(receiver -> receiver.addPotionEffect(
                new PotionEffect(type, duration, Math.max(0, amplifier), ambient, particles, true)));
    }

    private void executeFire(EnchantEffect effect, EffectContext context) {

        // La referencia del plugin decía "duration": vale igual que "ticks".
        int ticks = (int) resolveDouble(effect, context, "ticks", resolveDouble(effect, context, "duration", 60));
        receivers(effect, context, "target").forEach(receiver -> receiver.setFireTicks(
                Math.max(receiver.getFireTicks(), ticks)));
    }

    private void executeExplosion(EnchantEffect effect, EffectContext context) {

        Location location = targetLocation(context);
        float power = (float) resolveDouble(effect, context, "power", 1.0);
        boolean breakBlocks = Boolean.parseBoolean(effect.param("break-blocks", "false"));

        // El jugador como fuente, por lo mismo que en las acciones de ítems:
        // sin ella, el encantamiento dañaba a su propio portador.
        location.getWorld().createExplosion(location, power, false, breakBlocks, context.player());
    }

    private void executeTeleport(EnchantEffect effect, EffectContext context) {

        String mode = effect.param("to", "target");

        if (mode.equalsIgnoreCase("target") && context.target() != null) {
            context.player().teleport(context.target().getLocation());
        } else if (mode.equalsIgnoreCase("behind") && context.target() != null) {
            combatEffects.teleportBehind(context.player(), context.target());
        } else if (mode.equalsIgnoreCase("spawn")) {
            context.player().teleport(context.player().getWorld().getSpawnLocation());
        }
    }

    private void executeCommand(EnchantEffect effect, EffectContext context) {

        // La referencia del plugin decía "command": vale igual que "value".
        String command = effect.param("value", effect.param("command", ""));
        if (command.isBlank()) {
            return;
        }

        command = applyPlaceholders(command, context);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }

    private void executeMessage(EnchantEffect effect, EffectContext context) {

        String message = effect.param("value", "");
        if (message.isBlank()) {
            return;
        }

        message = applyPlaceholders(message, context);
        context.player().sendMessage(ComponentUtils.parse(message));
    }

    private String applyPlaceholders(String raw, EffectContext context) {

        String result = raw.replace("{player}", context.player().getName())
                .replace("%player%", context.player().getName())
                .replace("{level}", String.valueOf(context.level()));

        // De una criatura, su tipo y no su nombre: el nombre lo escribe cualquiera con una etiqueta y
        // esto también acaba en comandos de consola.
        if (context.target() != null) {
            result = result.replace("{target}", context.target() instanceof Player targetPlayer
                    ? targetPlayer.getName()
                    : context.target().getType().getKey().getKey());
        }

        return result;
    }

    /**
     * Reproduce un efecto completo de RPGRoll-FX por id.
     * <p>
     * PARTICLE dibuja una partícula vanilla suelta; PARTICLES dispara un
     * efecto ya compuesto. Integración blanda: sin el plugin no hace nada.
     */
    private void executeParticles(EnchantEffect effect, EffectContext context) {

        String effectId = effect.param("effect-id", effect.param("id", ""));

        if (effectId.isBlank()) {
            return;
        }

        com.sack.rpgroll.common.integration.ParticlesIntegration.play(
                effectId, context.player(), targetLocation(context));
    }

    private void executeParticle(EnchantEffect effect, EffectContext context) {

        Particle particle;

        try {
            particle = Particle.valueOf(effect.param("particle", "FLAME").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("✘ Partícula inválida en efecto de encantamiento: "
                    + effect.param("particle", ""));
            return;
        }

        int count = (int) resolveDouble(effect, context, "count", 20);
        Location location = targetLocation(context);

        location.getWorld().spawnParticle(particle, location, count, 0.3, 0.3, 0.3, 0.01);
    }

    private void executeSound(EnchantEffect effect, EffectContext context) {

        Sound sound;

        try {
            sound = Sound.valueOf(effect.param("sound", "ENTITY_PLAYER_HURT").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("✘ Sonido inválido en efecto de encantamiento: " + effect.param("sound", ""));
            return;
        }

        float volume = (float) resolveDouble(effect, context, "volume", 1.0);
        float pitch = (float) resolveDouble(effect, context, "pitch", 1.0);

        context.player().playSound(context.player().getLocation(), sound, volume, pitch);
    }

    private void executePickupItems(EnchantEffect effect, EffectContext context) {

        double radius = resolveDouble(effect, context, "radius", DEFAULT_PICKUP_RADIUS);

        // Al romper un bloque sus ítems aún no existen: salen en este mismo tick, después del evento.
        Bukkit.getScheduler().runTask(plugin, () -> lootEffects.pickup(context.player(), radius));
    }

    private Location targetLocation(EffectContext context) {

        if (context.at() != null) {
            return context.at().clone();
        }

        return context.target() != null ? context.target().getLocation() : context.player().getLocation();
    }

    /** Un número, {@code {clave}} del nivel o una fórmula entera; si no se puede calcular, {@code fallback}. */
    private double resolveDouble(EnchantEffect effect, EffectContext context, String key, double fallback) {

        String raw = effect.params().get(key);

        if (raw == null) {
            return fallback;
        }

        ConditionContext values = context.conditions();
        double value = Formula.eval(raw, name -> ConditionEvaluator.number(name, values));

        return Double.isFinite(value) ? value : fallback;
    }

}
