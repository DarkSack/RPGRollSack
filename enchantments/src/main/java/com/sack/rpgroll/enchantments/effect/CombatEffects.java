package com.sack.rpgroll.enchantments.effect;

import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Efectos de combate: robo de vida, sangrado, cadenas, movimiento e invocaciones. */
public class CombatEffects implements Listener {

    private static final int MAX_SUMMONS = 6;

    private final Plugin plugin;
    private final EnchantEffectExecutor executor;
    private final NamespacedKey allyKey;
    private final Map<UUID, BukkitTask> bleeding = new HashMap<>();
    private final Set<Entity> allies = new HashSet<>();

    CombatEffects(Plugin plugin, EnchantEffectExecutor executor) {
        this.plugin = plugin;
        this.executor = executor;
        this.allyKey = new NamespacedKey(plugin, "summoned-by");
    }

    // ------------------------------------------------------------------ sobre el golpe

    void reduce(EffectContext context, double percent, double flat) {
        if (context.event() instanceof EntityDamageEvent event) {
            double left = Math.max(0, 1 - Math.min(100, percent) / 100);
            event.setDamage(Math.max(0, event.getDamage() * left - flat));
        }
    }

    void lifesteal(EffectContext context, double percent, double max) {
        if (context.event() instanceof EntityDamageEvent event) {
            double heal = Math.min(max, event.getFinalDamage() * percent / 100);
            if (heal > 0) {
                context.player().heal(heal);
            }
        }
    }

    void thorns(EffectContext context, double percent, double max) {
        if (context.event() instanceof EntityDamageEvent event && context.target() != null
                && !context.target().equals(context.player())) {
            double amount = Math.min(max, event.getDamage() * percent / 100);
            if (amount > 0) {
                context.target().damage(amount, context.player());
            }
        }
    }

    // ------------------------------------------------------------------ daño que sigue

    /** Un sangrado por víctima: otro golpe lo empieza de nuevo, no lo suma. */
    void bleed(Player player, LivingEntity target, double amount, int times, int every) {

        BukkitTask previous = bleeding.remove(target.getUniqueId());

        if (previous != null) {
            previous.cancel();
        }

        int period = Math.max(1, every);
        int[] left = {Math.min(100, times)};

        bleeding.put(target.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin, () -> {

            if (left[0]-- <= 0 || !target.isValid() || target.isDead() || !player.isOnline()) {
                BukkitTask done = bleeding.remove(target.getUniqueId());
                if (done != null) {
                    done.cancel();
                }
                return;
            }

            // Ni empuja ni gasta la invulnerabilidad: no debe tapar los golpes de verdad.
            Vector velocity = target.getVelocity();
            int immune = target.getNoDamageTicks();
            target.setNoDamageTicks(0);
            executor.guarded(player, () -> target.damage(amount, player));

            if (target.isValid()) {
                target.setNoDamageTicks(immune);
                target.setVelocity(velocity);
            }

            target.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getEyeLocation(), 2, 0.2, 0.2, 0.2, 0);
        }, period, period));
    }

    void chain(EffectContext context, double amount, int jumps, double radius, double falloff) {

        Set<LivingEntity> hit = new HashSet<>();
        LivingEntity from = context.target() != null ? context.target() : context.player();
        hit.add(from);
        double damage = amount;

        for (int i = 0; i < Math.min(16, jumps); i++) {

            LivingEntity current = from;
            LivingEntity next = current.getLocation().getNearbyLivingEntities(Math.min(16, radius)).stream()
                    .filter(e -> e instanceof Enemy && !hit.contains(e) && isFairTarget(context.player(), e))
                    .min(java.util.Comparator.comparingDouble(
                            e -> e.getLocation().distanceSquared(current.getLocation())))
                    .orElse(null);

            if (next == null) {
                return;
            }

            spark(current.getEyeLocation(), next.getEyeLocation());
            hit.add(next);
            next.damage(damage, context.player());
            damage *= falloff;
            from = next;
        }
    }

    private static void spark(Location from, Location to) {

        Vector step = to.toVector().subtract(from.toVector());
        int points = Math.max(1, (int) (step.length() * 3));
        step.multiply(1.0 / points);
        Location at = from.clone();

        for (int i = 0; i <= points; i++) {
            at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 1, 0, 0, 0, 0);
            at.add(step);
        }
    }

    // ------------------------------------------------------------------ movimiento

    void pull(Player player, LivingEntity target, double strength) {

        Vector towards = player.getLocation().toVector().subtract(target.getLocation().toVector());

        if (!target.equals(player) && towards.lengthSquared() > 1) {
            target.setVelocity(towards.normalize().multiply(strength).setY(0.25));
        }
    }

    void dash(Player player, double strength, double vertical) {
        Vector direction = player.getLocation().getDirection().setY(0);
        if (direction.lengthSquared() > 1.0E-4) {
            player.setVelocity(direction.normalize().multiply(strength).setY(vertical));
            player.setFallDistance(0);
        }
    }

    /** A la espalda del objetivo, si ahí cabe el jugador y hay suelo. */
    void teleportBehind(Player player, LivingEntity target) {

        Location place = target.getLocation();
        Vector back = place.getDirection().setY(0);

        if (back.lengthSquared() < 1.0E-4) {
            return;
        }

        place.subtract(back.normalize().multiply(1.3));

        if (place.getBlock().isPassable() && !place.getBlock().isLiquid()
                && place.clone().add(0, 1, 0).getBlock().isPassable()
                && !place.clone().subtract(0, 1, 0).getBlock().isPassable()) {
            player.teleport(place);
        }
    }

    // ------------------------------------------------------------------ estado

    /** {@code which}: harmful, beneficial, all o una lista de pociones separadas por comas. */
    void cleanse(LivingEntity entity, String which) {

        String mode = which.trim().toLowerCase(Locale.ROOT);
        List<String> names = Stream.of(mode.split(",")).map(String::trim).toList();

        for (PotionEffect effect : List.copyOf(entity.getActivePotionEffects())) {

            boolean remove = switch (mode) {
                case "all" -> true;
                case "harmful" -> effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL;
                case "beneficial" -> effect.getType().getCategory() == PotionEffectTypeCategory.BENEFICIAL;
                default -> names.contains(effect.getType().getKey().getKey());
            };

            if (remove) {
                entity.removePotionEffect(effect.getType());
            }
        }
    }

    void revive(EffectContext context, double health) {

        if (!(context.event() instanceof EntityDamageEvent event)) {
            return;
        }

        Player player = context.player();
        var max = player.getAttribute(Attribute.MAX_HEALTH);

        event.setCancelled(true);
        player.setHealth(Math.max(1, Math.min(max == null ? 20 : max.getValue(), health)));
        player.setFireTicks(0);
        player.setFallDistance(0);
        player.setNoDamageTicks(40);
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 60, 0.4, 0.8,
                0.4, 0.3);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.1f);
    }

    // ------------------------------------------------------------------ aliados

    /** Lo que un efecto de área no debe tocar: el propio jugador, soportes, mascotas e invocaciones suyas. */
    boolean isFairTarget(Player player, LivingEntity entity) {
        return !entity.equals(player) && !(entity instanceof ArmorStand) && !entity.isDead()
                && !(entity instanceof Tameable pet && pet.isTamed())
                && !isAllyOf(entity, player);
    }

    private boolean isAllyOf(Entity entity, Player player) {
        return player.getUniqueId().toString().equals(
                entity.getPersistentDataContainer().get(allyKey, PersistentDataType.STRING));
    }

    void summon(EffectContext context, Location where, String rawType, int count, int duration, String name) {

        EntityType type;

        try {
            type = EntityType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            type = null;
        }

        if (type == null || type.getEntityClass() == null || !Mob.class.isAssignableFrom(type.getEntityClass())) {
            plugin.getLogger().warning("✘ Criatura inválida en efecto SUMMON: " + rawType);
            return;
        }

        Player player = context.player();
        allies.removeIf(ally -> !ally.isValid());
        long mine = allies.stream().filter(ally -> isAllyOf(ally, player)).count();

        for (int i = 0; i < count && mine + i < MAX_SUMMONS; i++) {

            Entity spawned = where.getWorld().spawn(where, type.getEntityClass(), entity -> {
                entity.setPersistent(false);
                entity.getPersistentDataContainer().set(allyKey, PersistentDataType.STRING,
                        player.getUniqueId().toString());
                if (!name.isBlank()) {
                    entity.customName(ComponentUtils.parse(name.replace("{player}", player.getName())));
                }
                if (entity instanceof Tameable pet) {
                    pet.setOwner(player);
                }
            });

            allies.add(spawned);

            if (spawned instanceof Mob mob && context.target() != null && !context.target().equals(player)) {
                mob.setTarget(context.target());
            }

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                allies.remove(spawned);
                if (spawned.isValid()) {
                    spawned.getWorld().spawnParticle(Particle.POOF, spawned.getLocation(), 10, 0.3, 0.5, 0.3, 0.02);
                    spawned.remove();
                }
            }, Math.max(20, duration));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAllyTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && isAllyOf(event.getEntity(), player)) {
            event.setCancelled(true);
        }
    }

    /** Lo invocado no suelta nada: si no, sería una granja. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAllyDeath(EntityDeathEvent event) {
        if (event.getEntity().getPersistentDataContainer().has(allyKey, PersistentDataType.STRING)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    public boolean isSummoned(Entity entity) {
        return entity.getPersistentDataContainer().has(allyKey, PersistentDataType.STRING);
    }

    public void shutdown() {
        allies.forEach(Entity::remove);
        allies.clear();
    }

}
