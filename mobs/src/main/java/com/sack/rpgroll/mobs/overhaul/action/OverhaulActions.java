package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Acciones nuevas del overhaul, pensadas para explosiones y habilidades de
 * variante: nubes de efecto, efectos (con fuego y daño opcionales) y empuje en área, bloques temporales,
 * esquirlas, teletransporte seguro, congelación, escudo de absorción, salto hacia el objetivo y efecto al objetivo.
 * Los bloques respetan {@code mobGriefing}, las protecciones (un
 * {@link TempBlocks#mayChange} por celda) y la explosión en curso.
 */
public final class OverhaulActions {

    public static final List<String> TYPES = List.of("EFFECT_CLOUD", "POTION_AREA", "PUSH_AREA", "TEMP_BLOCKS",
            "SHARDS", "TELEPORT_TARGETS", "FREEZE_AREA", "ABSORPTION_SHIELD", "LEAP", "POTION");

    private static final Set<Material> DANGEROUS = Set.of(Material.LAVA, Material.FIRE, Material.SOUL_FIRE,
            Material.MAGMA_BLOCK, Material.CACTUS, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE);

    private static final Map<UUID, Long> SHIELDS = new HashMap<>();

    private OverhaulActions() {
    }

    public static void registerAll(ActionRegistry registry, TempBlocks temp) {

        registry.register("EFFECT_CLOUD", (action, ctx) -> effectCloud(action, ctx));
        registry.register("POTION_AREA", (action, ctx) -> potionArea(action, ctx));
        registry.register("PUSH_AREA", (action, ctx) -> pushArea(action, ctx));
        registry.register("TEMP_BLOCKS", (action, ctx) -> tempBlocks(temp, action, ctx));
        registry.register("SHARDS", (action, ctx) -> shards(action, ctx));
        registry.register("TELEPORT_TARGETS", (action, ctx) -> teleportTargets(action, ctx));
        registry.register("FREEZE_AREA", (action, ctx) -> freezeArea(action, ctx));
        registry.register("ABSORPTION_SHIELD", (action, ctx) -> absorptionShield(action, ctx));
        registry.register("LEAP", (action, ctx) -> leap(action, ctx));
        registry.register("POTION", (action, ctx) -> potion(action, ctx));
    }

    // ============ Efectos ============

    private static void effectCloud(MobAction action, MobActionContext ctx) {

        PotionEffectType type = effect(action.param("effect", "POISON"));
        if (type == null) {
            return;
        }

        int amplifier = integer(action, "amplifier", 0);
        int duration = integer(action, "duration", 120);
        float radius = (float) decimal(action, "radius", 3.0);
        int cloudDuration = integer(action, "cloud-duration", 120);
        Color color = color(action.param("color", ""));

        Location at = center(action, ctx);
        at.getWorld().spawn(at, AreaEffectCloud.class, cloud -> {
            cloud.setRadius(radius);
            cloud.setDuration(cloudDuration);
            cloud.setRadiusPerTick(-radius / Math.max(1, cloudDuration) / 2);
            cloud.addCustomEffect(new PotionEffect(type, duration, amplifier), true);
            if (color != null) {
                cloud.setColor(color);
            }
        });
    }

    /** Dónde cae la acción: en la criatura o, con {@code at: target}, en su objetivo si lo tiene. */
    static Location center(MobAction action, MobActionContext ctx) {
        boolean onTarget = "target".equalsIgnoreCase(action.param("at", "self")) && ctx.target() != null;
        return (onTarget ? ctx.target() : ctx.mob()).getLocation();
    }

    /** Efecto solo al objetivo, esté a la distancia que esté. */
    private static void potion(MobAction action, MobActionContext ctx) {

        PotionEffectType type = effect(action.param("effect", "SLOWNESS"));
        if (type != null && ctx.target() != null) {
            ctx.target().addPotionEffect(
                    new PotionEffect(type, integer(action, "duration", 80), integer(action, "amplifier", 0)));
        }
    }

    private static void potionArea(MobAction action, MobActionContext ctx) {

        PotionEffectType type = effect(action.param("effect", "SLOWNESS"));
        if (type == null) {
            return;
        }

        PotionEffect effect = new PotionEffect(type, integer(action, "duration", 80), integer(action, "amplifier", 0));
        int fireTicks = integer(action, "fire-ticks", 0);
        double damage = decimal(action, "damage", 0);

        for (LivingEntity target : victims(ctx.mob(), decimal(action, "radius", 4.0))) {
            target.addPotionEffect(effect);
            if (fireTicks > 0) {
                target.setFireTicks(Math.max(target.getFireTicks(), fireTicks));
            }
            if (damage > 0) {
                ScriptedDamage.run(() -> target.damage(damage, ctx.mob()));
            }
        }
    }

    private static void pushArea(MobAction action, MobActionContext ctx) {

        double strength = decimal(action, "strength", 1.2);
        double vertical = decimal(action, "vertical", 0.4);
        Vector from = ctx.mob().getLocation().toVector();

        for (LivingEntity target : victims(ctx.mob(), decimal(action, "radius", 4.0))) {
            Vector push = target.getLocation().toVector().subtract(from);
            push = push.lengthSquared() < 1.0E-6 ? new Vector(0, 0, 0) : push.normalize().multiply(strength);
            target.setVelocity(target.getVelocity().add(push.setY(vertical)));
        }
    }

    /** La criatura salta hacia su objetivo; sin él, nada. */
    private static void leap(MobAction action, MobActionContext ctx) {

        if (ctx.target() == null) {
            return;
        }
        Vector toward = ctx.target().getLocation().toVector().subtract(ctx.mob().getLocation().toVector()).setY(0);
        if (toward.lengthSquared() > 1.0E-6) {
            toward.normalize().multiply(decimal(action, "strength", 1.0));
        }
        ctx.mob().setVelocity(toward.setY(decimal(action, "vertical", 0.4)));
    }

    private static void freezeArea(MobAction action, MobActionContext ctx) {

        int ticks = integer(action, "ticks", 100);
        for (LivingEntity target : victims(ctx.mob(), decimal(action, "radius", 4.0))) {
            target.setFreezeTicks(Math.max(target.getFreezeTicks(), ticks));
        }
    }

    private static void absorptionShield(MobAction action, MobActionContext ctx) {

        LivingEntity mob = ctx.mob();
        long now = System.currentTimeMillis();
        long recharge = (long) (decimal(action, "recharge", 10) * 1000);
        Long last = SHIELDS.get(mob.getUniqueId());

        if (last != null && now - last < recharge) {
            return;
        }

        double amount = decimal(action, "amount", 4);
        AttributeInstance max = mob.getAttribute(Attribute.MAX_ABSORPTION);
        if (max != null && max.getBaseValue() < amount) {
            max.setBaseValue(amount);
        }
        if (mob.getAbsorptionAmount() < amount) {
            mob.setAbsorptionAmount(amount);
            SHIELDS.put(mob.getUniqueId(), now);
        }
        if (SHIELDS.size() > 4096) {
            SHIELDS.entrySet().removeIf(entry -> now - entry.getValue() > 600_000);
        }
    }

    // ============ Bloques ============

    private static void tempBlocks(TempBlocks temp, MobAction action, MobActionContext ctx) {

        Material material = Material.matchMaterial(action.param("block", "SNOW"));
        if (material == null || !material.isBlock()) {
            return;
        }

        LivingEntity mob = ctx.mob();
        Location center = mob.getLocation();
        Runnable place = () -> placeTempBlocks(temp, action, mob, center, material);

        // El evento de explosión llega antes de que se rompan los bloques: puestos ya, quedarían sobre el cráter.
        if (ExplosionScope.active()) {
            temp.nextTick(ExplosionScope.later(place));
        } else {
            place.run();
        }
    }

    private static void placeTempBlocks(TempBlocks temp, MobAction action, LivingEntity mob, Location center,
            Material material) {

        World world = center.getWorld();
        int radius = integer(action, "radius", 3);
        int count = integer(action, "count", 8);
        int seconds = Math.max(3, Math.min(10, integer(action, "seconds", 5)));
        boolean onlyAir = Boolean.parseBoolean(action.param("only-air", "true"));

        List<int[]> candidates = groundCells(world, center, radius);
        Collections.shuffle(candidates);

        BlockData data = material.createBlockData();
        Set<Long> refused = new HashSet<>();
        for (int[] cell : candidates) {
            if (!temp.mayChange(mob, world.getBlockAt(cell[0], cell[1], cell[2]), data)) {
                refused.add(TempBlockPlan.key(cell[0], cell[1], cell[2]));
            }
        }

        List<int[]> cells = TempBlockPlan.cells(candidates, refused, ExplosionScope.griefing(world), onlyAir,
                cell -> world.getBlockAt(cell[0], cell[1], cell[2]).getType().isAir(), count);

        for (int[] cell : cells) {
            temp.place(world.getBlockAt(cell[0], cell[1], cell[2]), data, seconds * 20L);
        }
    }

    /** Celdas de aire con suelo sólido debajo, cerca de la altura del centro (hasta el fondo de un cráter). */
    private static List<int[]> groundCells(World world, Location center, int radius) {

        List<int[]> cells = new ArrayList<>();
        int cy = center.getBlockY();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                int x = center.getBlockX() + dx;
                int z = center.getBlockZ() + dz;
                for (int y = cy + 1; y >= cy - 4; y--) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType().isAir() && block.getRelative(0, -1, 0).getType().isSolid()) {
                        cells.add(new int[]{x, y, z});
                        break;
                    }
                }
            }
        }

        return cells;
    }

    // ============ Proyectiles y teletransporte ============

    private static void shards(MobAction action, MobActionContext ctx) {

        LivingEntity mob = ctx.mob();
        int count = integer(action, "count", 8);
        double damage = decimal(action, "damage", 3);
        double spread = Math.toRadians(decimal(action, "spread", 60));
        Location origin = mob.getLocation().add(0, mob.getHeight() * 0.6, 0);

        Vector base = ctx.target() != null
                ? ctx.target().getEyeLocation().toVector().subtract(origin.toVector())
                : origin.getDirection();
        if (base.lengthSquared() < 1.0E-6) {
            base = new Vector(1, 0, 0);
        }
        base.normalize();

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            Vector direction = base.clone()
                    .rotateAroundY(random.nextDouble(-spread / 2, spread / 2))
                    .add(new Vector(0, random.nextDouble(0, 0.25), 0))
                    .normalize();
            mob.getWorld().spawn(origin, Arrow.class, arrow -> {
                arrow.setShooter(mob);
                arrow.addScoreboardTag(ScriptedDamage.PROJECTILE_TAG);
                arrow.setDamage(damage);
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                arrow.setVelocity(direction.multiply(1.4));
            });
        }
    }

    private static void teleportTargets(MobAction action, MobActionContext ctx) {

        int distance = Math.max(2, integer(action, "distance", 8));
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (LivingEntity target : victims(ctx.mob(), decimal(action, "radius", 4.0))) {

            if (!(target instanceof Player player)) {
                continue;
            }

            World world = player.getWorld();
            Location from = player.getLocation();
            List<int[]> candidates = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                double angle = random.nextDouble(Math.PI * 2);
                int d = random.nextInt(2, distance + 1);
                int x = from.getBlockX() + (int) Math.round(Math.cos(angle) * d);
                int z = from.getBlockZ() + (int) Math.round(Math.sin(angle) * d);
                for (int y = from.getBlockY() + 3; y >= from.getBlockY() - 3; y--) {
                    candidates.add(new int[]{x, y, z});
                }
            }

            SafeTeleport.pick(candidates,
                    c -> c[1] - 1 > world.getMinHeight() && world.getBlockAt(c[0], c[1] - 1, c[2]).getType().isSolid(),
                    c -> passable(world.getBlockAt(c[0], c[1], c[2])) && passable(world.getBlockAt(c[0], c[1] + 1, c[2])),
                    c -> DANGEROUS.contains(world.getBlockAt(c[0], c[1] - 1, c[2]).getType())
                            || DANGEROUS.contains(world.getBlockAt(c[0], c[1], c[2]).getType()))
                    .ifPresent(c -> {
                        Location to = new Location(world, c[0] + 0.5, c[1], c[2] + 0.5, from.getYaw(), from.getPitch());
                        // Teletransporte de plugin: las protecciones pueden cancelarlo.
                        player.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN);
                    });
        }
    }

    private static boolean passable(Block block) {
        return block.isPassable() && !block.isLiquid() && !DANGEROUS.contains(block.getType());
    }

    // ============ Ayudantes ============

    /** Jugadores (supervivencia/aventura) y criaturas no hostiles en el radio, sin el propio mob. */
    private static List<LivingEntity> victims(LivingEntity mob, double radius) {

        List<LivingEntity> result = new ArrayList<>();
        for (Entity nearby : mob.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof LivingEntity living) || living.equals(mob) || living.isDead()) {
                continue;
            }
            if (living.getLocation().distanceSquared(mob.getLocation()) > radius * radius) {
                continue;
            }
            if (living instanceof Player player) {
                if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
                    result.add(player);
                }
            } else if (!(living instanceof Enemy)) {
                result.add(living);
            }
        }
        return result;
    }

    @SuppressWarnings("deprecation")
    private static PotionEffectType effect(String name) {
        return Registry.EFFECT.get(NamespacedKey.minecraft(name.trim().toLowerCase(Locale.ROOT)));
    }

    private static Color color(String hex) {
        if (hex == null || hex.isBlank()) {
            return null;
        }
        try {
            return Color.fromRGB(Integer.parseInt(hex.replace("#", "").trim(), 16));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int integer(MobAction action, String key, int fallback) {
        try {
            return Integer.parseInt(action.param(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double decimal(MobAction action, String key, double fallback) {
        try {
            return Double.parseDouble(action.param(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

}
