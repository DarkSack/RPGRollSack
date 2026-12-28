package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Talar: saber qué bloques son un árbol y volver a plantarlo. */
final class Forester {
    /** Lo más que abarca un árbol: troncos, bloques en total, y a cuánto del punto de corte. */
    private static final int LOGS = 256, ALL = 900, FAR = 12;
    /** Con menos hojas de las que crecen solas no es un árbol: es una casa, una cerca o un tronco suelto. */
    private static final int LEAFY = 4;
    /** Lo que puede haber de aire entre la punta del tronco y su copa. */
    private static final int CROWN = 6;
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private Forester() {}

    /** El tronco del que cuelga ese bloque: él mismo, o el que marcan las distancias de las hojas. Null si no es de un árbol. */
    static Block trunk(Block b) {
        while (!Tag.LOGS.isTagged(b.getType())) {
            if (!(b.getBlockData() instanceof Leaves l) || l.isPersistent()) return null;
            Block closer = null;
            for (BlockFace f : SIDES) {
                Block n = near(b, f.getModX(), f.getModY(), f.getModZ(), b);
                if (n != null && (Tag.LOGS.isTagged(n.getType()) ? l.getDistance() == 1 : n.getBlockData() instanceof Leaves m && m.getDistance() < l.getDistance())) closer = n;
            }
            if (closer == null) return null;
            b = closer;
        }
        return b;
    }

    /** El árbol al que pertenece ese tronco, en el orden en que se corta: las hojas y luego los troncos de arriba abajo. Vacío si no es un árbol. */
    static Deque<Block> tree(Block start) {
        List<Block> logs = new ArrayList<>(List.of(start)), leaves = new ArrayList<>();
        Set<Block> seen = new HashSet<>(logs);
        for (int i = 0; i < logs.size() && logs.size() < LOGS; i++) {
            Block b = logs.get(i);
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                Block n = near(b, x, y, z, start);
                if (n != null && !seen.contains(n) && Tag.LOGS.isTagged(n.getType())) {
                    seen.add(n);
                    logs.add(n);
                }
            }
        }
        if (!crowned(logs, start)) return new ArrayDeque<>();
        List<Block> edge = logs;
        for (int far = 1; far < 7 && !edge.isEmpty(); far++) {
            List<Block> next = new ArrayList<>();
            for (Block b : edge) for (BlockFace f : SIDES) {
                Block n = near(b, f.getModX(), f.getModY(), f.getModZ(), start);
                // Una hoja a menos distancia de otro tronco es del árbol de al lado
                if (n == null || seen.size() >= ALL || seen.contains(n) || !(n.getBlockData() instanceof Leaves l) || l.isPersistent() || l.getDistance() < far) continue;
                seen.add(n);
                next.add(n);
            }
            leaves.addAll(next);
            edge = next;
        }
        if (leaves.size() < LEAFY) return new ArrayDeque<>();
        Comparator<Block> down = Comparator.comparingInt(Block::getY).reversed();
        leaves.sort(down);
        logs.sort(down);
        leaves.addAll(logs);
        return new ArrayDeque<>(leaves);
    }

    /**
     * Si todo lo que llega al suelo acaba en una copa: sigue en otro tronco o tiene encima hojas que crecieron solas. La pared de una casa acaba en su
     * techo, y un montón de troncos, al aire, aunque las hojas de un árbol vecino los toquen.
     */
    private static boolean crowned(List<Block> logs, Block start) {
        for (Block b : logs) {
            Block below = near(b, 0, -1, 0, start);
            if (below == null || !below.isSolid() || Tag.LOGS.isTagged(below.getType()) || Tag.LEAVES.isTagged(below.getType())) continue;
            Block top = b;
            for (Block up; (up = near(top, 0, 1, 0, start)) != null && Tag.LOGS.isTagged(up.getType()); ) top = up;
            if (!bends(top, start) && !leafy(top, start)) return false;
        }
        return true;
    }

    private static boolean bends(Block top, Block start) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            Block n = near(top, x, 1, z, start);
            if (n != null && Tag.LOGS.isTagged(n.getType())) return true;
        }
        return false;
    }

    private static boolean leafy(Block top, Block start) {
        for (int y = 1; y <= CROWN; y++) {
            Block n = near(top, 0, y, 0, start);
            if (n == null) return false;
            if (n.getBlockData() instanceof Leaves l) return !l.isPersistent();
            if (!n.isPassable()) return false;
        }
        return false;
    }

    private static Block near(Block b, int x, int y, int z, Block start) {
        int nx = b.getX() + x, ny = b.getY() + y, nz = b.getZ() + z;
        if (Math.abs(nx - start.getX()) > FAR || Math.abs(nz - start.getZ()) > FAR || ny < b.getWorld().getMinHeight() || ny >= b.getWorld().getMaxHeight()
                || !b.getWorld().isChunkLoaded(nx >> 4, nz >> 4)) return null;
        return b.getWorld().getBlockAt(nx, ny, nz);
    }

    /** Pone en el sitio de un tronco recién cortado el brote de su especie, si lleva uno en la bodega y ahí agarra. */
    static void plant(VehicleService service, Vehicle v, Block b, Material log, Player pilot) {
        Material sapling = sapling(log);
        if (sapling == null || !b.isEmpty() || !b.canPlace(sapling.createBlockData())) return;
        for (int i = 0; i < v.cargo().size(); i++) {
            if (v.cargo().get(i).getType() != sapling || v.cargo().get(i).hasItemMeta()) continue;
            if (!Protection.canPlace(pilot, List.of(b), null)) return;
            v.cargo().extract(i, 1, false);
            service.placed(v);
            b.setType(sapling);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_GRASS_PLACE, 1, 1);
            return;
        }
    }

    /** El brote de un tronco, o null si no lo tiene. */
    static Material sapling(Material log) {
        if (!log.name().endsWith("_LOG")) return null;
        String kind = log.name().substring(0, log.name().length() - 4).replace("STRIPPED_", "");
        return Material.getMaterial(kind.equals("MANGROVE") ? "MANGROVE_PROPAGULE" : kind + "_SAPLING");
    }
}
