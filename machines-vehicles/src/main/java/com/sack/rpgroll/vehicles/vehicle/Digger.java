package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.DigMath;
import com.sack.rpgroll.vehicles.drive.Section;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Pica lo que el taladro tiene delante y lo lleva a la bodega. */
public final class Digger implements Listener {
    private final VehicleService service;
    private final Set<Material> deny;
    /** Mientras se rompe un bloque, lo que cae cerca va aquí y no al suelo. */
    private Location capturing;
    private final List<ItemStack> captured = new ArrayList<>();

    Digger(VehicleService service, Set<Material> deny) {
        this.service = service;
        this.deny = deny;
    }

    /** Un tick de taladro. {@code allowed}: cuántos bloques puede romper aún. Devuelve cuántos rompió. */
    int dig(World w, Vehicle v, Player pilot, int age, int allowed) {
        double power = v.stat(SlotType.FRONT, "hardness", 0), rate = v.stat(SlotType.FRONT, "rate", 0);
        int broken = 0;
        boolean first = true;
        if (age < v.retryAt) return 0; // el aviso se queda a la vista
        while (true) {
            Block b = next(w, v);
            if (b == null) {
                if (first) v.status = "on";
                stop(v);
                return broken;
            }
            float hard = b.getType().getHardness();
            if (hard < 0 || hard > power || deny.contains(b.getType()) || b.getState(false) instanceof TileState || service.isDevice(b)) {
                v.status = "stuck"; // no lo frena: encendido, tiene que poder irse
                stop(v);
                return broken;
            }
            long cost = DigMath.energy(hard, v.stat(SlotType.FRONT, "energy", 1));
            if (v.energy < cost) {
                v.status = "no_energy";
                stop(v);
                return broken;
            }
            if (!v.status.equals("full") && !v.status.equals("protected")) v.status = "digging"; // esos duran hasta que rompa uno o suelte
            if (first) {
                v.progress += DigMath.progress(hard, rate);
                first = false;
                if (age % 4 == 0) dust(b);
            }
            if (v.progress < 1 || broken >= allowed) {
                v.progress = Math.min(v.progress, 1);
                if (age % 4 == 2) crack(v, b, (float) v.progress);
                return broken;
            }
            if (!breakBlock(v, b, pilot, hard)) {
                stop(v);
                v.retryAt = age + 10;
                return broken;
            }
            v.energy -= cost;
            v.progress -= 1;
            v.target = null;
            v.status = "digging";
            broken++;
        }
    }

    /** Suelta el bloque a medias. */
    void stop(Vehicle v) {
        if (v.target != null) crack(v, v.target, 0);
        v.target = null;
        v.progress = 0;
    }

    /** El bloque más cercano de la primera capa que no esté vacía; sigue con el que ya tenía si aún vale. */
    private static Block next(World w, Vehicle v) {
        double reach = v.def.drillReach() + v.stat(SlotType.FRONT, "reach", 0);
        for (List<Section.Cell> layer : Section.layers(v.x, v.y, v.z, v.yaw, v.def.drillStart(), reach, v.def.tunnelWidth(), v.def.tunnelHeight())) {
            Block best = null;
            double near = Double.MAX_VALUE;
            for (Section.Cell c : layer) {
                if (c.y() < w.getMinHeight() || c.y() >= w.getMaxHeight() || !w.isChunkLoaded(c.x() >> 4, c.z() >> 4)) continue;
                Block b = w.getBlockAt(c.x(), c.y(), c.z());
                if (b.isPassable() || b.isLiquid()) continue;
                if (b.equals(v.target)) return b;
                double d = Math.pow(c.x() + .5 - v.x, 2) + Math.pow(c.y() + .5 - v.y - 1, 2) + Math.pow(c.z() + .5 - v.z, 2);
                if (d < near) {
                    near = d;
                    best = b;
                }
            }
            if (best == null) continue;
            if (v.target != null) crack(v, v.target, 0);
            v.progress = v.target == null ? v.progress : 0;
            v.target = best;
            return best;
        }
        return null;
    }

    private boolean breakBlock(Vehicle v, Block b, Player pilot, float hard) {
        Material type = b.getType();
        service.settle(b.getChunk()); // lo de antes de una caída, antes de tocar nada
        if (b.getType() != type) return false; // ese bloque ya estaba picado
        DeviceInventory cargo = v.cargo();
        ItemStack tool = tool(b, hard);
        List<ItemStack> drops = b.getDrops(tool).stream().filter(s -> !s.isEmpty()).toList();
        if (!cargo.insertAll(drops, 0, cargo.size(), true)) {
            v.status = "full";
            return false;
        }
        String material = b.getType().name();
        Location at = b.getLocation().add(.5, .5, .5);
        List<ItemStack> got;
        capturing = at;
        captured.clear();
        try {
            MachineBreakEvent e = new MachineBreakEvent(b, pilot, tool, -1);
            if (!e.callEvent()) {
                v.status = "protected";
                return false;
            }
            var sounds = b.getBlockData().getSoundGroup();
            b.getWorld().playSound(at, sounds.getBreakSound(), .8f, .9f);
            b.setType(b.getBlockData() instanceof Waterlogged l && l.isWaterlogged() ? Material.WATER : Material.AIR, true);
            got = new ArrayList<>(e.isDropItems() ? drops : List.of());
            got.addAll(captured);
        } finally {
            capturing = null;
            captured.clear();
        }
        List<byte[]> stored = new ArrayList<>();
        for (ItemStack s : got) {
            int in = cargo.insert(s, false);
            if (in > 0) stored.add(s.asQuantity(in).serializeAsBytes());
            // Lo de otro plugin o una antorcha que se cae no se pudo contar antes: si no cabe, queda en el suelo.
            if (in < s.getAmount()) b.getWorld().dropItem(at, s.asQuantity(s.getAmount() - in));
        }
        service.dug(v, b, material, stored);
        return true;
    }

    /** De hierro hasta la dureza 3 y de diamante por encima; pala o hacha si el bloque la pide. */
    private static ItemStack tool(Block b, float hard) {
        String kind = hard > 3 ? "DIAMOND_" : "IRON_";
        for (String t : new String[] {"PICKAXE", "SHOVEL", "AXE"}) {
            ItemStack s = new ItemStack(Material.valueOf(kind + t));
            if (b.isPreferredTool(s)) return s;
        }
        return new ItemStack(Material.valueOf(kind + "PICKAXE"));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent e) {
        if (capturing == null || !e.getLocation().getWorld().equals(capturing.getWorld()) || e.getLocation().distanceSquared(capturing) > 4) return;
        captured.add(e.getEntity().getItemStack().clone());
        e.setCancelled(true);
    }

    /** Vacía un bloque sin dar nada: su mineral ya está en una bodega. */
    void clear(Block b) {
        capturing = b.getLocation().add(.5, .5, .5);
        try {
            b.setType(Material.AIR, true);
        } finally {
            capturing = null;
            captured.clear();
        }
    }

    private static void dust(Block b) {
        Location c = b.getLocation().add(.5, .5, .5);
        b.getWorld().spawnParticle(Particle.BLOCK, c, 14, .4, .4, .4, 0, b.getBlockData());
        b.getWorld().playSound(c, b.getBlockData().getSoundGroup().getHitSound(), .7f, .7f);
    }

    private static void crack(Vehicle v, Block b, float progress) {
        if (v.body == null) return;
        Location l = b.getLocation();
        for (Player p : b.getWorld().getPlayersSeeingChunk(b.getX() >> 4, b.getZ() >> 4)) p.sendBlockDamage(l, Math.min(1, progress), v.body.root().getEntityId());
    }
}
