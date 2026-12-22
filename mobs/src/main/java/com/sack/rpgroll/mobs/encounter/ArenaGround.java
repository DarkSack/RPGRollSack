package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.overhaul.action.ProtectedLand;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lo que una pelea pregunta al terreno. */
public class ArenaGround {

    /** Desniveles que se prueban, del más cercano al más lejano. */
    private static final int[] STEPS = {0, 1, -1, 2, -2, 3, -3, 4, -4};
    private static final int BOSS_HEIGHT = 3;
    private static final int BOSS_DISTANCE = 3;

    private final ProtectedLand land;
    private final ActionRegistry actions;

    public ArenaGround(ProtectedLand land, ActionRegistry actions) {
        this.land = land;
        this.actions = actions;
    }

    /** Id del bioma, sin {@code minecraft:}. */
    public String biome(Block block) {
        return block.getBiome().getKey().getKey();
    }

    /** Parte de la arena, de 0 a 1, con {@code height} bloques libres a la altura del altar, más o menos. */
    public double openShare(Block altar, double radius, int height) {
        if (!free(altar.getRelative(0, 1, 0), height)) {
            return 0; // bajo un techo bajo: lo que haya encima de él no cuenta
        }
        List<Block> points = points(altar, radius);
        return points.stream().filter(point -> floor(point.getRelative(0, 1, 0), height) != null).count()
                / (double) points.size();
    }

    /** ¿Toca algún terreno protegido? */
    public boolean covered(Block altar, double radius) {
        return points(altar, radius).stream().anyMatch(land::covers);
    }

    private static List<Block> points(Block altar, double radius) {
        List<Block> points = new ArrayList<>(List.of(altar));
        for (double share : new double[] {0.3, 0.65, 1}) {
            for (int i = 0; i < 12; i++) {
                double angle = Math.PI * 2 * i / 12;
                points.add(altar.getRelative((int) Math.round(Math.cos(angle) * radius * share), 0,
                        (int) Math.round(Math.sin(angle) * radius * share)));
            }
        }
        return points;
    }

    /** El hueco de esa columna con suelo debajo y {@code height} bloques libres, o {@code null}. */
    private static Block floor(Block at, int height) {
        for (int step : STEPS) {
            Block feet = at.getRelative(0, step, 0);
            if (feet.getRelative(0, -1, 0).isSolid() && free(feet, height)) {
                return feet;
            }
        }
        return null;
    }

    private static boolean free(Block feet, int height) {
        for (int y = 0; y < height; y++) {
            Block block = feet.getRelative(0, y, 0);
            if (!block.isPassable() || block.isLiquid()) {
                return false;
            }
        }
        return true;
    }

    /** Dónde poner al jefe: a unos bloques del centro, o encima del altar si no cabe en ningún lado. */
    public Location spot(Location center) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8;
            Block feet = floor(center.clone().add(Math.cos(angle) * BOSS_DISTANCE, 0, Math.sin(angle) * BOSS_DISTANCE)
                    .getBlock(), BOSS_HEIGHT);
            if (feet != null) {
                return feet.getLocation().add(0.5, 0, 0.5);
            }
        }
        return center.clone();
    }

    /** Altura del suelo en ese punto del borde, o la del centro si no se ve. */
    public double surface(Location center, double x, double z) {
        World world = center.getWorld();
        Block feet = floor(world.getBlockAt((int) Math.floor(x), center.getBlockY(), (int) Math.floor(z)), 1);
        return feet == null ? center.getY() : feet.getY();
    }

    /** ¿Tiene camino hasta él? */
    public boolean reaches(LivingEntity boss, Player player) {
        if (!(boss instanceof Mob mob)) {
            return true;
        }
        var path = mob.getPathfinder().findPath(player);
        Location end = path == null ? null : path.getFinalPoint();
        return end != null && end.distanceSquared(player.getLocation()) <= 9;
    }

    /** Aparece a su lado, con el aviso del Teletransportador. */
    public void visit(LivingEntity boss, Player player) {
        actions.execute(new MobAction("BLINK_NEAR", Map.of("warn-ticks", "20")),
                new MobActionContext(boss, null, player));
    }

}
