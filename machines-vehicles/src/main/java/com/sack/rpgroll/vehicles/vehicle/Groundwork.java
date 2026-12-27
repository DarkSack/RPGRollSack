package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.DigMath;
import com.sack.rpgroll.vehicles.drive.Section;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Lo que las máquinas le hacen al suelo: tapar huecos con lo que llevan en la bodega y compactarlo. */
final class Groundwork {
    /** Más hondo no se rellena: es un barranco. */
    private static final int DEPTH = 3, LEVEL_DEPTH = 8;

    private final VehicleService service;

    Groundwork(VehicleService service) {
        this.service = service;
    }

    /** Un tick. Devuelve cuántos bloques cambió. */
    int work(World w, Vehicle v, Player pilot, SlotType at, int age, int allowed) {
        ModuleDef tool = v.module(at);
        Work work = tool.work();
        if (age < v.retryAt) return 0;
        long cost = DigMath.energy(1, v.stats().mul("dig-energy"));
        v.ground = Math.min(2, v.ground + tool.stat("rate", 0) * v.stats().mul("dig-rate") / 20);
        int done = 0;
        while (true) {
            Block b = work.type() == Work.Type.CONVERT ? floor(w, v, work) : hole(w, v, at, work);
            int from = b == null || work.type() == Work.Type.CONVERT ? -1 : material(v, work);
            if (b == null || work.fill() && from < 0) break;
            if (v.ground < 1 || done >= allowed) {
                v.behind = work.fill();
                break;
            }
            if (v.energy < cost) {
                v.status = "no_energy";
                break;
            }
            Material to = from < 0 ? work.convert().get(b.getType()) : v.cargo().get(from).getType();
            if (!Protection.canPlace(pilot, List.of(b), null)) {
                v.status = "protected";
                v.retryAt = age + 10;
                break;
            }
            if (from >= 0) {
                v.cargo().extract(from, 1, false);
                service.placed(v);
            }
            b.setType(to, true);
            b.getWorld().playSound(b.getLocation(), b.getBlockData().getSoundGroup().getPlaceSound(), .6f, .8f);
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(.5, 1.05, .5), 6, .4, .05, .4, 0, b.getBlockData());
            v.energy -= cost;
            v.ground -= 1;
            v.status = from < 0 ? "compacting" : "filling";
            done++;
        }
        return done;
    }

    /** El primer bloque de suelo que se puede compactar bajo la máquina, de delante a atrás. */
    private Block floor(World w, Vehicle v, Work work) {
        int width = work.width() > 0 ? work.width() : v.def.tunnelWidth();
        double half = v.def.length() / 2;
        for (List<Section.Cell> layer : Section.layers(v.x, (int) Math.floor(v.y - .45), v.z, v.yaw, -half, half, width).reversed()) {
            for (Section.Cell c : layer) {
                if (!w.isChunkLoaded(c.x() >> 4, c.z() >> 4)) continue;
                Block b = w.getBlockAt(c.x(), c.y(), c.z());
                if (work.convert().containsKey(b.getType()) && !b.getRelative(BlockFace.UP).getType().isOccluding() && !service.digger().untouchable(b)) return b;
            }
        }
        return null;
    }

    /** El hueco del suelo más cercano por delante, desde el fondo. */
    private Block hole(World w, Vehicle v, SlotType at, Work work) {
        int width = work.width() > 0 ? work.width() : v.def.tunnelWidth(), y = work.level() && v.level != null ? v.level - 1 : (int) Math.floor(v.y - .45), most = work.level() ? LEVEL_DEPTH : DEPTH;
        float yaw = (float) (v.yaw + v.def.slots().get(at).yaw());
        for (List<Section.Cell> layer : Section.layers(v.x, y, v.z, yaw, v.def.drillStart(), v.def.drillReach() + v.stats().sum("reach"), width)) {
            for (Section.Cell c : layer) {
                if (!w.isChunkLoaded(c.x() >> 4, c.z() >> 4)) continue;
                Block b = w.getBlockAt(c.x(), y, c.z());
                if (!open(b)) continue;
                int deep = 1;
                while (deep < most && open(b.getRelative(BlockFace.DOWN))) {
                    b = b.getRelative(BlockFace.DOWN);
                    deep++;
                }
                if (!open(b.getRelative(BlockFace.DOWN))) return b;
            }
        }
        return null;
    }

    static boolean open(Block b) {
        return b.isEmpty() || b.isPassable() && !b.isLiquid() && b.isReplaceable();
    }

    /** La casilla de la bodega con algo que sirva para tapar, o -1. */
    private static int material(Vehicle v, Work work) {
        for (int i = 0; i < v.cargo().size(); i++) {
            ItemStack s = v.cargo().get(i);
            if (!s.isEmpty() && s.getType().isBlock() && s.getType().isSolid() && !s.hasItemMeta() && work.only().has(s.getType())) return i;
        }
        return -1;
    }
}
