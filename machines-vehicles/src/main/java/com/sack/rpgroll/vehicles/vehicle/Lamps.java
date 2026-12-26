package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La luz de verdad de los faros: bloques de luz que solo existen en la pantalla de quien está cerca. En el mundo no se pone nada, así que
 * no hay nada que limpiar tras un corte (y los monstruos siguen apareciendo).
 */
final class Lamps {
    private static final int EVERY = 5;

    private final Map<UUID, Map<Block, Integer>> shown = new HashMap<>();

    /** Vuelve a calcular lo iluminado. {@code all}: lo manda entero, para quien acaba de llegar. */
    void update(World w, Vehicle v, boolean all) {
        Map<Block, Integer> now = new HashMap<>();
        double rad = Math.toRadians(v.yaw), fx = -Math.sin(rad), fz = Math.cos(rad), half = v.def.length() / 2 + .8;
        for (ModuleDef m : v.fitted()) {
            int level = (int) Math.min(15, m.stat("light", 0));
            if (level <= 0) continue;
            double beam = m.stat("beam", 0);
            if (beam <= 0) {
                double back = m.slot() == SlotType.LIGHTS_REAR ? -half : 0;
                spot(now, w, v.x + fx * back, v.y + 1.2, v.z + fz * back, level);
                continue;
            }
            Block last = null;
            for (double d = half; d <= half + beam; d++) { // hasta la pared, un punto cada pocos bloques y el último
                Block b = at(w, v.x + fx * d, v.y + 1.2, v.z + fz * d);
                if (b == null || b.getType().isOccluding()) break;
                last = b;
                if ((int) (d - half) % EVERY == 0) spot(now, b, level);
            }
            if (last != null) spot(now, last, level);
        }
        Map<Block, Integer> before = shown.put(v.id, now);
        if (before != null) before.forEach((b, level) -> { if (!now.containsKey(b)) send(b, b.getBlockData()); });
        now.forEach((b, level) -> { if (all || before == null || !level.equals(before.get(b))) send(b, light(level)); });
    }

    void off(Vehicle v) {
        Map<Block, Integer> before = shown.remove(v.id);
        if (before != null) before.keySet().forEach(b -> { if (b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) send(b, b.getBlockData()); });
    }

    private static Block at(World w, double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        return by < w.getMinHeight() || by >= w.getMaxHeight() || !w.isChunkLoaded(bx >> 4, bz >> 4) ? null : w.getBlockAt(bx, by, bz);
    }

    private static void spot(Map<Block, Integer> now, World w, double x, double y, double z, int level) {
        Block b = at(w, x, y, z);
        if (b != null) spot(now, b, level);
    }

    private static void spot(Map<Block, Integer> now, Block b, int level) {
        if (b.isEmpty()) now.merge(b, level, Math::max);
    }

    private static BlockData light(int level) {
        Levelled l = (Levelled) Material.LIGHT.createBlockData();
        l.setLevel(level);
        return l;
    }

    private static void send(Block b, BlockData data) {
        for (Player p : b.getWorld().getPlayersSeeingChunk(b.getX() >> 4, b.getZ() >> 4)) p.sendBlockChange(b.getLocation(), data);
    }
}
