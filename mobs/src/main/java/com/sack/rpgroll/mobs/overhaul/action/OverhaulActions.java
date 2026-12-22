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
import org.bukkit.Particle;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Acciones nuevas del overhaul, pensadas para explosiones y habilidades de
 * variante: nubes de efecto, efectos (con fuego y daño opcionales) y empuje en área, bloques temporales,
 * esquirlas, teletransporte seguro, congelación, escudo de absorción, salto hacia el objetivo, efecto al objetivo,
 * aparecer a su lado y golpe en círculo con aviso.
 * Los bloques respetan {@code mobGriefing}, las protecciones (un
 * {@link TempBlocks#mayChange} por celda) y la explosión en curso.
 */
public final class OverhaulActions {

    public static final List<String> TYPES = List.of("EFFECT_CLOUD", "POTION_AREA", "PUSH_AREA", "TEMP_BLOCKS",
            "SHARDS", "TELEPORT_TARGETS", "FREEZE_AREA", "ABSORPTION_SHIELD", "LEAP", "POTION", "BLINK_NEAR", "BLAST");

    private static final Set<Material> DANGEROUS = Set.of(Material.LAVA, Material.FIRE, Material.SOUL_FIRE,
            Material.MAGMA_BLOCK, Material.CACTUS, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE);

    /** Cada cuánto se vuelve a dibujar el círculo de {@code BLAST}. */
    private static final int BLAST_REDRAW_TICKS = 5;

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
        registry.register("BLINK_NEAR", (action, ctx) -> blinkNear(temp, action, ctx));
        registry.register("BLAST", (action, ctx) -> blast(temp, action, ctx));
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

    /** Efecto solo al objetivo, esté a la distancia que esté; con {@code apply-to: self}, a la propia criatura. */
    private static void potion(MobAction action, MobActionContext ctx) {

        PotionEffect effect = potionEffect(action);
        LivingEntity receiver = "self".equalsIgnoreCase(action.param("apply-to", "target")) ? ctx.mob() : ctx.target();
        if (effect != null && receiver != null) {
            receiver.addPotionEffect(effect);
        }
    }

    /** {@code null} si no existe. */
    static PotionEffect potionEffect(MobAction action) {
        PotionEffectType type = effect(action.param("effect", "SLOWNESS"));
        return type == null ? null
                : new PotionEffect(type, integer(action, "duration", 80), integer(action, "amplifier", 0));
    }

    private static void potionArea(MobAction action, MobActionContext ctx) {

        PotionEffect effect = potionEffect(action);
        if (effect == null) {
            return;
        }

        if (Boolean.parseBoolean(action.param("allies", "false"))) {
            within(ctx.mob(), decimal(action, "radius", 4.0)).stream().filter(Enemy.class::isInstance)
                    .forEach(ally -> ally.addPotionEffect(effect));
            return;
        }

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

    /** La criatura salta hacia su objetivo; sin él, nada. Con {@code to: target}, cae donde está ahora tras {@code ticks}. */
    private static void leap(MobAction action, MobActionContext ctx) {

        if (ctx.target() == null) {
            return;
        }
        Vector toward = ctx.target().getLocation().toVector().subtract(ctx.mob().getLocation().toVector()).setY(0);
        if ("target".equalsIgnoreCase(action.param("to", ""))) {
            double up = ctx.target().getLocation().getY() - ctx.mob().getLocation().getY();
            ctx.mob().setVelocity(aimed(toward.getX(), Math.clamp(up, -8, 8), toward.getZ(),
                    Math.clamp(integer(action, "ticks", 20), 8, 40)));
            return;
        }
        if (toward.lengthSquared() > 1.0E-6) {
            toward.normalize().multiply(decimal(action, "strength", 1.0));
        }
        ctx.mob().setVelocity(toward.setY(decimal(action, "vertical", 0.4)));
    }

    /** Con qué velocidad se salta para recorrer eso en {@code ticks}, con la gravedad y el roce del juego. */
    static Vector aimed(double x, double y, double z, int ticks) {
        double flat = 1 + 0.6 * 0.91 * (1 - Math.pow(0.91, ticks - 1)) / 0.09;
        double up = (y + 3.92 * ticks) * 0.02 / (1 - Math.pow(0.98, ticks)) - 3.92;
        return new Vector(x / flat, up, z / flat);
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

            // Teletransporte de plugin: las protecciones pueden cancelarlo.
            landing(world, candidates, from).ifPresent(
                    to -> player.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN));
        }
    }

    /** El primero con suelo, sitio para el cuerpo y nada que queme, mirando como {@code from}. */
    private static Optional<Location> landing(World world, List<int[]> candidates, Location from) {
        return SafeTeleport.pick(candidates,
                c -> c[1] - 1 > world.getMinHeight() && world.getBlockAt(c[0], c[1] - 1, c[2]).isSolid(),
                c -> passable(world.getBlockAt(c[0], c[1], c[2])) && passable(world.getBlockAt(c[0], c[1] + 1, c[2])),
                c -> DANGEROUS.contains(world.getBlockAt(c[0], c[1] - 1, c[2]).getType())
                        || DANGEROUS.contains(world.getBlockAt(c[0], c[1], c[2]).getType()))
                .map(c -> new Location(world, c[0] + 0.5, c[1], c[2] + 0.5, from.getYaw(), from.getPitch()));
    }

    /** Suena y echa partículas donde está, y a los {@code warn-ticks} aparece cerca de su objetivo. */
    private static void blinkNear(TempBlocks temp, MobAction action, MobActionContext ctx) {

        LivingEntity mob = ctx.mob();
        LivingEntity target = ctx.target();
        if (target == null) {
            return;
        }

        int min = Math.max(1, integer(action, "min-distance", 3));
        int max = Math.clamp(integer(action, "max-distance", 5), min, 16);
        Particle particle = particle(action.param("particle", "PORTAL"));
        String sound = action.param("sound", "entity.enderman.teleport");

        blinkEffect(mob, particle, sound);
        temp.later(() -> {
            if (!mob.isValid() || !target.isValid() || !mob.getWorld().equals(target.getWorld())) {
                return;
            }
            landing(mob.getWorld(), ring(target.getLocation(), min, max), mob.getLocation()).ifPresent(to -> {
                mob.teleport(to);
                blinkEffect(mob, particle, sound);
            });
        }, Math.max(1, integer(action, "warn-ticks", 10)));
    }

    private static void blinkEffect(LivingEntity mob, Particle particle, String sound) {
        Location at = mob.getLocation();
        at.getWorld().playSound(at, sound, 1, 1);
        if (particle != null) {
            at.getWorld().spawnParticle(particle, at.add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.1);
        }
    }

    /** Celdas entre {@code min} y {@code max} bloques del centro, en columnas al azar y de arriba abajo. */
    private static List<int[]> ring(Location center, int min, int max) {
        List<int[]> columns = new ArrayList<>();
        for (int dx = -max; dx <= max; dx++) {
            for (int dz = -max; dz <= max; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance >= min * min && distance <= max * max) {
                    columns.add(new int[]{dx, dz});
                }
            }
        }
        Collections.shuffle(columns);
        List<int[]> cells = new ArrayList<>();
        for (int[] column : columns) {
            for (int dy = 3; dy >= -3; dy--) {
                cells.add(new int[]{center.getBlockX() + column[0], center.getBlockY() + dy,
                        center.getBlockZ() + column[1]});
            }
        }
        return cells;
    }

    /**
     * Dibuja el círculo y, a los {@code fuse-ticks}, daña a quien siga dentro, con {@code end-particle} y
     * {@code end-sound}. Ni explosión ni bloques.
     */
    private static void blast(TempBlocks temp, MobAction action, MobActionContext ctx) {
        blastStep(temp, action, ctx.mob(), center(action, ctx), Math.max(0, integer(action, "fuse-ticks", 30)));
    }

    private static void blastStep(TempBlocks temp, MobAction action, LivingEntity mob, Location center,
            int ticksLeft) {

        double radius = decimal(action, "radius", 3);
        double damage = decimal(action, "damage", 8);
        Particle particle = particle(action.param("particle", "FLAME"));
        if (particle != null) {
            int points = Math.clamp((int) (radius * 8), 8, 64);
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                center.getWorld().spawnParticle(particle,
                        center.clone().add(Math.cos(angle) * radius, 0.2, Math.sin(angle) * radius), 1, 0, 0, 0, 0);
            }
        }
        if (ticksLeft > 0) {
            int step = Math.min(BLAST_REDRAW_TICKS, ticksLeft);
            temp.later(() -> blastStep(temp, action, mob, center, ticksLeft - step), step);
            return;
        }
        Particle end = particle(action.param("end-particle", ""));
        if (end != null) {
            center.getWorld().spawnParticle(end, center.clone().add(0, 0.5, 0), (int) (radius * 3), radius / 2, 0.3,
                    radius / 2, 0);
        }
        String sound = action.param("end-sound", "");
        if (!sound.isBlank()) {
            center.getWorld().playSound(center, sound, 1, 1);
        }
        for (Entity nearby : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (nearby instanceof LivingEntity target && within(target, mob, center, radius) && victim(target)) {
                ScriptedDamage.run(() -> target.damage(damage, mob));
            }
        }
    }

    private static boolean passable(Block block) {
        return block.isPassable() && !block.isLiquid() && !DANGEROUS.contains(block.getType());
    }

    // ============ Ayudantes ============

    /** Jugadores (supervivencia/aventura) y criaturas no hostiles en el radio, sin el propio mob. */
    private static List<LivingEntity> victims(LivingEntity mob, double radius) {

        return within(mob, radius).stream().filter(OverhaulActions::victim).toList();
    }

    private static boolean victim(LivingEntity living) {
        return living instanceof Player player
                ? player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE
                : !(living instanceof Enemy);
    }

    /** Los vivos en el radio, sin él. */
    private static List<LivingEntity> within(LivingEntity mob, double radius) {
        List<LivingEntity> result = new ArrayList<>();
        for (Entity nearby : mob.getNearbyEntities(radius, radius, radius)) {
            if (nearby instanceof LivingEntity living && within(living, mob, mob.getLocation(), radius)) {
                result.add(living);
            }
        }
        return result;
    }

    private static boolean within(LivingEntity living, LivingEntity mob, Location center, double radius) {
        return !living.equals(mob) && !living.isDead()
                && living.getLocation().distanceSquared(center) <= radius * radius;
    }

    /** {@code null} si no existe o necesita más datos que su nombre. */
    public static Particle particle(String name) {
        try {
            Particle particle = Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
            return particle.getDataType() == Void.class ? particle : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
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
