package com.sack.rpgroll.mobs.overhaul.difficulty;

import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.elite.Endurance;
import com.sack.rpgroll.mobs.overhaul.variant.Originals;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.rarity.MobRarities;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Dificultad por dimensión, región y nivel del grupo: se fija al aparecer (más vida) y se nota en cada golpe y en la
 * experiencia. Se registra después de {@link MobRarities}, para contar la vida que ya le dio su rareza.
 */
public final class DifficultyService implements Listener {

    private static final NamespacedKey KEY = new NamespacedKey("rpgroll-mobs", "difficulty");

    /** De dónde sale el factor de un sitio. */
    public record Breakdown(double place, double region, double group, int players, double factor) {
    }

    private final BooleanSupplier enabled;
    private final Supplier<DifficultySettings> settings;
    private final Supplier<EliteRules.Limits> limits;
    private final MobRarities rarities;
    private final Function<Location, Set<String>> regionIds;
    private final Function<Player, OptionalInt> level;

    /** @param level nivel de personaje; vacío sin el core */
    public DifficultyService(BooleanSupplier enabled, Supplier<DifficultySettings> settings,
            Supplier<EliteRules.Limits> limits, MobRarities rarities, Function<Location, Set<String>> regionIds,
            Function<Player, OptionalInt> level) {
        this.enabled = enabled;
        this.settings = settings;
        this.limits = limits;
        this.rarities = rarities;
        this.regionIds = regionIds;
        this.level = level;
    }

    /** ¿Está encendido {@code overhaul.difficulty}? */
    public boolean enabled() {
        return enabled.getAsBoolean();
    }

    public DifficultySettings settings() {
        return settings.get();
    }

    /** El factor con el que apareció; 1 si no lleva. */
    public double of(LivingEntity entity) {
        Double factor = entity.getPersistentDataContainer().get(KEY, PersistentDataType.DOUBLE);
        return factor == null ? 1 : factor;
    }

    /** Lo que multiplica sus golpes. */
    public double damage(LivingEntity entity) {
        return enabled.getAsBoolean() ? settings.get().damage(of(entity)) : 1;
    }

    public Breakdown at(Location location) {

        DifficultySettings s = settings.get();
        World world = location.getWorld();

        List<Integer> levels = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            if ((player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                    && player.getLocation().distanceSquared(location) <= s.group().radius() * s.group().radius()) {
                level.apply(player).ifPresent(levels::add);
            }
        }

        Double region = regionIds.apply(location).stream().map(s.regions()::get).filter(Objects::nonNull)
                .max(Double::compare).orElse(null);
        String environment = world.getEnvironment().name();

        return new Breakdown(s.place(world.getName(), environment), region == null ? 1 : region, s.group(levels),
                levels.size(), s.factor(world.getName(), environment, region, levels));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {

        LivingEntity entity = event.getEntity();
        SpawnReason reason = event.getSpawnReason();
        if (!enabled.getAsBoolean() || !(entity instanceof Enemy) || reason == SpawnReason.SPAWNER
                || reason == SpawnReason.TRIAL_SPAWNER || entity.getPersistentDataContainer().has(KEY)
                || !(Originals.is(entity) || rarities.eligible(entity, reason))) {
            return;
        }

        AttributeInstance health = VariantApplier.instance(entity, "max_health");
        if (health == null) {
            return;
        }

        double factor = bearable(entity, health.getValue(), at(event.getLocation()).factor());
        if (factor == 1) {
            return;
        }

        entity.getPersistentDataContainer().set(KEY, PersistentDataType.DOUBLE, factor);
        health.removeModifier(KEY);
        health.addModifier(new AttributeModifier(KEY, factor - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        entity.setHealth(health.getValue());
    }

    /** El factor, bajado hasta que matarla no pase de {@code max-seconds}; nunca la deja con menos vida de la suya. */
    private double bearable(LivingEntity entity, double health, double factor) {
        if (factor <= 1) {
            return factor;
        }
        double seconds = Endurance.seconds(health, value(entity, "armor"), value(entity, "armor_toughness"), 0, 0,
                limits.get());
        return Math.max(1, Math.min(factor, limits.get().maxSeconds() / seconds));
    }

    private static double value(LivingEntity entity, String attribute) {
        AttributeInstance instance = VariantApplier.instance(entity, attribute);
        return instance == null ? 0 : instance.getValue();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        LivingEntity attacker = attacker(event);
        double multiplier = attacker == null ? 1 : damage(attacker);
        if (multiplier != 1) {
            event.setDamage(event.getDamage() * multiplier);
        }
    }

    /**
     * Quien da un golpe, dispara o explota; {@code null} si no es una criatura, o si es una habilidad: esa ya trae
     * escrito su daño.
     */
    public static LivingEntity attacker(EntityDamageByEntityEvent event) {

        Entity damager = event.getDamager();
        if (ScriptedDamage.active() || damager.getScoreboardTags().contains(ScriptedDamage.PROJECTILE_TAG)) {
            return null;
        }
        return switch (event.getCause()) {
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE, ENTITY_EXPLOSION -> {
                Object source = damager instanceof Projectile projectile ? projectile.getShooter() : damager;
                yield source instanceof LivingEntity living && !(living instanceof Player) ? living : null;
            }
            default -> null;
        };
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        double factor = of(event.getEntity());
        if (factor != 1 && enabled.getAsBoolean() && settings.get().experience()) {
            event.setDroppedExp((int) Math.round(event.getDroppedExp() * factor));
        }
    }

}
