package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.drive.DigMath;
import com.sack.rpgroll.vehicles.drive.Section;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pica lo que el taladro tiene delante y lo lleva a la bodega. */
public final class Digger implements Listener {
    private final VehicleService service;
    private final Set<Material> deny;
    /** Mientras se rompe un bloque, lo que cae cerca va aquí y no al suelo. */
    private Location capturing;
    private final List<ItemStack> captured = new ArrayList<>();
    /** El último {@link #next} dejó algo por ser demasiado duro. */
    private boolean blocked;

    Digger(VehicleService service, Set<Material> deny) {
        this.service = service;
        this.deny = deny;
    }

    /**
     * Un tick de herramienta. {@code at}: la ranura que trabaja; {@code allowed}: cuántos bloques puede romper aún. Devuelve cuántos rompió.
     */
    int dig(World w, Vehicle v, Player pilot, SlotType at, int age, int allowed) {
        ModuleDef mount = v.module(at), tool = mount.work().type() == Work.Type.ARM ? v.module(SlotType.TOOL) : mount;
        if (tool == null || age < v.retryAt) return 0; // el aviso se queda a la vista
        double power = tool.stat("hardness", 0), rate = tool.stat("rate", 0) * v.stats().mul("dig-rate") * (v.heat >= Vehicle.WARM ? .5 : 1);
        int broken = 0;
        boolean first = true;
        while (true) {
            Block b = next(w, v, at, tool.work(), power);
            if (b == null) {
                if (first) v.status = blocked ? "stuck" : "on"; // no queda nada, o solo lo que no puede
                stop(v);
                return broken;
            }
            float hard = b.getType().getHardness();
            if (untouchable(b, hard, power)) {
                v.status = "stuck"; // no lo frena: encendido, tiene que poder irse
                stop(v);
                return broken;
            }
            long cost = DigMath.energy(hard, v.stats().mul("dig-energy"));
            if (v.energy < cost) {
                v.status = "no_energy";
                stop(v);
                v.retryAt = age + 10;
                return broken;
            }
            if (!v.status.equals("full") && !v.status.equals("protected")) v.status = "digging"; // esos duran hasta que rompa uno o suelte
            if (first) {
                v.progress += DigMath.progress(hard, rate);
                v.heat += rate / 20 * v.stats().mul("heat");
                first = false;
                if (age % 4 == 0) dust(b);
            }
            if (v.progress < 1 || broken >= allowed) {
                v.progress = Math.min(v.progress, 1);
                if (age % 4 == 2) crack(v, b, (float) v.progress);
                return broken;
            }
            Material was = b.getType();
            if (!breakBlock(v, b, pilot, hard)) {
                if (v.status.equals("protected")) v.tree.clear(); // por falta de sitio o de energía, en cambio, lo retoma
                stop(v);
                v.retryAt = age + 10;
                return broken;
            }
            v.energy -= cost;
            v.progress -= 1;
            v.target = null;
            v.status = "digging";
            if (tool.work().replant()) Forester.plant(service, v, b, was, pilot);
            broken++;
        }
    }

    boolean untouchable(Block b, float hard, double power) {
        return hard < 0 || hard > power || deny.contains(b.getType()) || b.getState(false) instanceof TileState || service.isDevice(b);
    }

    /** Si ningún vehículo puede quitar ni cambiar ese bloque. */
    boolean untouchable(Block b) {
        return untouchable(b, b.getType().getHardness(), Double.MAX_VALUE);
    }

    /** Suelta el bloque a medias. */
    void stop(Vehicle v) {
        if (v.target != null) crack(v, v.target, 0);
        v.target = null;
        v.progress = 0;
    }

    /** El bloque que toca ahora; sigue con el que ya tenía si aún vale. Null si no hay nada que picar. */
    private Block next(World w, Vehicle v, SlotType at, Work work, double power) {
        blocked = false;
        Block log = work.fell() ? standing(w, v, power) : null;
        if (log != null) return log;
        List<List<Block>> layers = work.type() == Work.Type.HEAD ? List.of(volume(w, v, work)) : ahead(w, v, at, work);
        if (v.shift != null && !v.shift.blocking.isEmpty()) layers.addFirst(v.shift.blocking);
        for (List<Block> layer : layers) {
            Block best = null;
            double least = Double.MAX_VALUE;
            for (Block b : layer) {
                if (b.isLiquid() || b.isEmpty()) continue;
                if (v.shift != null && v.rover != null && !v.rover.may(b)) continue; // un trabajador no toca más que lo suyo
                if (work.only().empty() ? b.isPassable() : !work.only().has(b.getType())) continue;
                // Con lista o en una palada, lo que no puede romper no lo para: lo deja y sigue con lo demás
                if ((!work.only().empty() || work.type() == Work.Type.HEAD) && untouchable(b, b.getType().getHardness(), power)) {
                    blocked |= work.only().empty();
                    continue;
                }
                if (b.equals(v.target)) return b;
                double d = work.type() == Work.Type.HEAD ? -b.getY() * 100 - square(b.getX() - v.aim.getX()) - square(b.getZ() - v.aim.getZ()) // de arriba abajo y el centro al final
                        : square(b.getX() + .5 - v.x) + square(b.getY() + .5 - v.y - 1) + square(b.getZ() + .5 - v.z);
                if (d < least) {
                    least = d;
                    best = b;
                }
            }
            if (best == null) continue;
            Block trunk = work.fell() ? Forester.trunk(best) : null;
            if (trunk != null && v.shift != null && v.rover != null && !v.rover.may(trunk)) trunk = null; // el de fuera de su zona se queda
            if (trunk != null) {
                v.trunk = trunk;
                v.tree.addAll(Forester.tree(trunk));
                log = standing(w, v, power);
                if (log != null) return log;
            }
            return take(v, best);
        }
        return null;
    }

    private static Block take(Vehicle v, Block b) {
        if (b.equals(v.target)) return b;
        if (v.target != null) crack(v, v.target, 0);
        v.progress = v.target == null ? v.progress : 0;
        v.target = b;
        return b;
    }

    /** Lo siguiente del árbol a medio talar, o null si no hay o si la máquina ya se fue. */
    private Block standing(World w, Vehicle v, double power) {
        if (!v.tree.isEmpty() && (!v.trunk.getWorld().equals(w) || square(v.trunk.getX() + .5 - v.x) + square(v.trunk.getZ() + .5 - v.z) > square(v.def.drillReach() + v.armReach() + 3))) v.tree.clear();
        for (Block b; (b = v.tree.peek()) != null; v.tree.poll()) {
            Material m = b.getType();
            if ((Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m)) && !untouchable(b, m.getHardness(), power)) return take(v, b);
        }
        return null;
    }

    private static double square(double d) { return d * d; }

    static List<List<Block>> ahead(World w, Vehicle v, SlotType at, Work work) {
        double reach = v.def.drillReach() + v.stats().sum("reach");
        int width = work.width() > 0 ? work.width() : v.def.tunnelWidth(), height = work.height() > 0 ? work.height() : v.def.tunnelHeight();
        List<List<Block>> out = new ArrayList<>();
        float yaw = (float) (v.yaw + v.def.slots().get(at).yaw());
        int floor = work.level() && v.level != null ? v.level : (int) Math.floor(v.y + .55);
        for (List<Section.Cell> layer : Section.layers(v.x, floor + work.from(), v.z, yaw, v.def.drillStart(), reach, width)) {
            List<Block> blocks = new ArrayList<>();
            for (Section.Cell c : layer) {
                if (!w.isChunkLoaded(c.x() >> 4, c.z() >> 4)) continue;
                for (int y = Math.max(w.getMinHeight(), c.y()); y < Math.min(w.getMaxHeight(), c.y() + height); y++) blocks.add(w.getBlockAt(c.x(), y, c.z()));
            }
            out.add(blocks);
        }
        return out;
    }

    /** Lo que abarca el cucharón alrededor de donde apunta. Nunca lo que sostiene a la propia máquina. */
    static List<Block> volume(World w, Vehicle v, Work work) {
        if (v.aim == null) return List.of();
        List<Block> out = new ArrayList<>();
        int half = (work.width() - 1) / 2, extra = (work.width() - 1) % 2;
        int top = v.aimFace == BlockFace.UP ? v.aim.getY() : v.aim.getY() + work.height() / 2;
        for (int y = top; y > top - work.height() && y >= w.getMinHeight(); y--) {
            for (int x = v.aim.getX() - half; x <= v.aim.getX() + half + extra; x++) {
                for (int z = v.aim.getZ() - half; z <= v.aim.getZ() + half + extra; z++) {
                    if (y < v.y && under(v, x, z)) continue;
                    if (y < w.getMaxHeight() && w.isChunkLoaded(x >> 4, z >> 4)) out.add(w.getBlockAt(x, y, z));
                }
            }
        }
        return out;
    }

    /** Si esa columna queda bajo la máquina. */
    static boolean under(Vehicle v, int x, int z) {
        return square(x + .5 - v.x) + square(z + .5 - v.z) < square(Math.max(v.def.width(), v.def.length()) / 2 + .4);
    }

    /** Si el brazo llega hasta ese bloque. */
    boolean reaches(Vehicle v, Block b) {
        SlotType at = v.armSlot();
        if (at != null && v.module(at).work().shape().hangs()) {
            Work w = v.module(at).work();
            var foot = v.def.slots().get(at);
            double yaw = Math.toRadians(v.yaw), dx = b.getX() + .5 - v.x, dz = b.getZ() + .5 - v.z, far = Math.hypot(dx, dz);
            double r = v.def.turret() ? Math.sqrt(Math.max(0, far * far - foot.x() * foot.x())) - foot.z() : far;
            return ArmMath.hangs(w.shape(), w.boom() * foot.scale(), w.stick() * foot.scale(), r, b.getY() + 1 - v.y - foot.y(), dx * Math.cos(yaw) + dz * Math.sin(yaw), dz * Math.cos(yaw) - dx * Math.sin(yaw));
        }
        if (at != null && v.module(at).work().shape().narrow() && !v.def.turret()
                && Math.abs(ArmMath.off(v.yaw + v.def.slots().get(at).yaw(), Math.toDegrees(Math.atan2(v.x - b.getX() - .5, b.getZ() + .5 - v.z)))) > 40) return false;
        return square(b.getX() + .5 - v.x) + square(b.getY() + .5 - v.y - 1) + square(b.getZ() + .5 - v.z) <= square(v.armReach() + 1);
    }

    /** Dónde trabaja el brazo: el bloque que mira el piloto, si llega y no es el que sostiene a la máquina. */
    void aim(World w, Vehicle v, Player pilot) {
        double reach = v.armReach();
        Location eye = pilot.getEyeLocation();
        var hit = w.rayTraceBlocks(eye, eye.getDirection(), reach + 6, FluidCollisionMode.NEVER, true);
        Block b = hit == null ? null : hit.getHitBlock();
        if (b != null && !reaches(v, b)) b = null;
        if (b != null && b.getY() < v.y && under(v, b.getX(), b.getZ())) b = null;
        v.aim = b;
        v.aimFace = b == null ? null : hit.getHitBlockFace();
    }

    boolean breakBlock(Vehicle v, Block b, Player pilot, float hard) {
        Material type = b.getType();
        service.settle(b.getChunk()); // lo de antes de una caída, antes de tocar nada
        if (b.getType() != type) return false; // ese bloque ya estaba picado
        DeviceInventory cargo = v.cargo();
        ItemStack tool = tool(b, hard, v);
        int[] smelted = new int[1];
        List<ItemStack> drops = b.getDrops(tool).stream().filter(s -> !s.isEmpty()).map(s -> refine(v, s, smelted)).filter(java.util.Objects::nonNull).toList();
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
            if (in > 0) Arms.loaded(v, s, in);
            // Lo de otro plugin o una antorcha que se cae no se pudo contar antes: si no cabe, queda en el suelo.
            if (in < s.getAmount()) b.getWorld().dropItem(at, s.asQuantity(s.getAmount() - in));
        }
        v.energy = Math.max(0, v.energy - smelted[0] * (long) v.stats().sum("smelt"));
        service.dug(v, b, material, stored);
        return true;
    }

    /** De hierro hasta la dureza 3 y de diamante por encima, o siempre si rompe obsidiana: hay menas de otros plugins que lo piden; pala o hacha si el bloque la pide. Con los encantamientos de los módulos. */
    private static ItemStack tool(Block b, float hard, Vehicle v) {
        String kind = hard > 3 || v.fitted().stream().anyMatch(m -> m.stat("hardness", 0) >= 50) ? "DIAMOND_" : "IRON_";
        ItemStack best = new ItemStack(Material.valueOf(kind + "PICKAXE"));
        for (String t : new String[] {"PICKAXE", "SHOVEL", "AXE"}) {
            ItemStack s = new ItemStack(Material.valueOf(kind + t));
            if (b.isPreferredTool(s)) {
                best = s;
                break;
            }
        }
        if (v.stats().has("silk")) best.addUnsafeEnchantment(Enchantment.SILK_TOUCH, 1);
        else if (v.stats().has("fortune")) best.addUnsafeEnchantment(Enchantment.FORTUNE, (int) v.stats().sum("fortune"));
        return best;
    }

    /** Lo que hacen el filtro, el horno y la sierra con lo recién picado: null = se tira. */
    private ItemStack refine(Vehicle v, ItemStack s, int[] smelted) {
        if (s.hasItemMeta()) return s; // lo de otro plugin no se toca
        for (ModuleDef m : v.fitted()) {
            ModuleDef.Turn turn = m.turns().get(s.getType());
            if (turn != null) return new ItemStack(turn.to(), s.getAmount() * turn.amount());
            if (!m.items().has(s.getType())) continue;
            if (m.stat("trash", 0) > 0) return null;
            double cost = m.stat("smelt", 0);
            Material out = cost > 0 && v.energy > cost * (smelted[0] + s.getAmount()) * 2 ? smelts().get(s.getType()) : null;
            if (out == null) continue;
            smelted[0] += s.getAmount();
            return new ItemStack(out, s.getAmount());
        }
        return s;
    }

    private Map<Material, Material> smelts;

    /** Lo que da el horno del juego, leído una vez. */
    private Map<Material, Material> smelts() {
        if (smelts != null) return smelts;
        smelts = new EnumMap<>(Material.class);
        for (var it = Bukkit.recipeIterator(); it.hasNext(); ) {
            if (it.next() instanceof FurnaceRecipe f && f.getInputChoice() instanceof RecipeChoice.MaterialChoice c && f.getResult().getAmount() == 1 && !f.getResult().hasItemMeta()) {
                for (Material m : c.getChoices()) smelts.putIfAbsent(m, f.getResult().getType());
            }
        }
        return smelts;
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
