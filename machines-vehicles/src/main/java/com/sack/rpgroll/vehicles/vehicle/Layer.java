package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.DigMath;
import com.sack.rpgroll.vehicles.drive.Section;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pone bloques de la bodega: pavimenta, levanta muros, tiende tuberías, hinca pilotes, vierte y amasa concreto. */
final class Layer {
    private static final String WATER = "water";
    private static final int BUCKET = 1000;

    private final VehicleService service;
    private final UtilitiesApi api;

    Layer(VehicleService service, UtilitiesApi api) {
        this.service = service;
        this.api = api;
    }

    // --- Colocar ---

    /** Un tick de {@code PLACE}. Devuelve cuántos bloques puso. */
    int lay(World w, Vehicle v, Player p, SlotType at, int now, int allowed) {
        ModuleDef tool = v.module(at);
        Work work = tool.work();
        if (now < v.retryAt || !choose(v, work, now)) return 0;
        if (work.once() && v.pile == null) v.pile = pile(w, v, at, work);
        List<Block> cells = work.once() ? List.copyOf(v.pile) : cells(w, v, at, work);
        double power = tool.stat("hardness", 0);
        v.status = "on";
        fill(v, tool);
        int done = 0;
        boolean refused = false;
        for (Block b : cells) {
            if (v.refused.contains(b)) {
                refused = true;
                continue;
            }
            boolean hard = work.swap() && !Groundwork.open(b) && !b.isLiquid() && service.digger().untouchable(b, b.getType().getHardness(), power);
            if (hard && work.once()) { // tope: roca madre, o algo que no puede quitar
                v.pile.clear();
                break;
            }
            if (hard || !wanted(v, b, work)) {
                if (work.once()) v.pile.remove(b);
                continue;
            }
            v.status = "laying";
            if (v.ground < 1 || done >= allowed) {
                v.behind = true; // que no deje huecos
                return done;
            }
            if (!put(v, p, b, now, each(v, work))) {
                if (!refuse(v, b)) return done;
                refused = true;
                if (!work.once()) continue;
                v.pile = null;
                v.drill = false;
                Arms.note(v, now, "protected");
                return done;
            }
            if (work.once()) v.pile.remove(b);
            v.laid = b;
            if (work.swap() && work.height() == 1) ramp(v, p, b, now);
            done++;
            if (!choose(v, work, now)) return done;
        }
        if (work.once() && v.pile.isEmpty()) {
            v.pile = null;
            v.drill = false;
            Arms.note(v, now, "piled");
        }
        if (refused) v.status = "protected";
        return done;
    }

    /** Lo que otro no deja tocar se pregunta una sola vez: ni avisos en cadena, ni parar lo que sí se puede. */
    private static boolean refuse(Vehicle v, Block b) {
        if (!v.status.equals("protected")) return false;
        if (v.refused.size() > 500) v.refused.clear();
        return v.refused.add(b);
    }

    private static void fill(Vehicle v, ModuleDef tool) {
        v.ground = Math.min(2, v.ground + tool.stat("rate", 0) * v.stats().mul("dig-rate") / 20);
    }

    /** Elige qué poner la primera vez, y no cambia: lo que saca del suelo también va a la bodega. Sin nada, se apaga. */
    private boolean choose(Vehicle v, Work work, int now) {
        if (v.laying == null) for (int i = 0; i < v.cargo().size() && v.laying == null; i++) {
            ItemStack s = v.cargo().get(i);
            if (!s.isEmpty() && usable(s, work)) v.laying = s.asOne();
        }
        if (v.laying != null && where(v) >= 0 && (each(v, work) == 1 || count(v, v.laying.getType()) > 1)) return true;
        v.drill = false;
        v.pile = null;
        Arms.note(v, now, "no_material");
        return false;
    }

    /** Una losa que hace de suelo va entera: gasta dos. */
    private static int each(Vehicle v, Work work) { return work.swap() && !work.once() && Tag.SLABS.isTagged(v.laying.getType()) ? 2 : 1; }

    private static int where(Vehicle v) {
        for (int i = 0; i < v.cargo().size(); i++) if (v.laying.isSimilar(v.cargo().get(i))) return i;
        return -1;
    }

    private boolean usable(ItemStack s, Work work) {
        String id = api.idOf(s).orElse(null);
        if (id != null) {
            return api.type(id).isPresent() && work.devices().stream().anyMatch(d -> d.endsWith("*") ? id.startsWith(d.substring(0, d.length() - 1)) : d.equals(id));
        }
        Material m = s.getType();
        if (s.hasItemMeta() || !m.isBlock() || m.isAir() || m.hasGravity() || !(work.only().empty() ? work.devices().isEmpty() && m.isSolid() : work.only().has(m))) return false;
        BlockData data = m.createBlockData();
        // Lo que ocupa dos bloques o guarda algo por dentro se pone con la mano
        boolean two = data instanceof Bed || data instanceof Bisected && !(data instanceof Stairs) && !(data instanceof TrapDoor);
        return !two && !(data.createBlockState() instanceof TileState);
    }

    /** Si ahí falta un bloque de los que pone. */
    private boolean wanted(Vehicle v, Block b, Work work) {
        Material m = v.laying.getType();
        boolean device = m == Material.BARRIER;
        if (device ? service.isDevice(b) : b.getType() == m) return false;
        if (!work.swap() && !Groundwork.open(b) && !b.isLiquid() || !device && !b.canPlace(m.createBlockData())) return false;
        // En un escalón, sobre la fila de abajo va la rampa y no otra losa entera
        if (work.swap() && work.height() == 1 && Groundwork.open(b) && paved(b.getRelative(BlockFace.DOWN), m)) return false;
        return !m.isCollidable() || !taken(v, b);
    }

    /** Si hay alguien, u otra máquina, en ese hueco. */
    private boolean taken(Vehicle v, Block b) {
        return !b.getWorld().getNearbyEntities(BoundingBox.of(b), LivingEntity.class::isInstance).isEmpty()
                || service.hauler().at(v, b.getLocation().add(.5, .5, .5)) != null;
    }

    /** Las celdas que tocan ahora: lo que se pica, de arriba abajo; lo que se levanta, de abajo arriba. */
    private static List<Block> cells(World w, Vehicle v, SlotType at, Work work) {
        boolean behind = v.def.slots().get(at).yaw() != 0;
        double start = v.def.drillStart(), reach = !behind ? v.def.drillReach() + v.stats().sum("reach") : work.swap() ? start + .5 : start + 1.1;
        int floor = (int) Math.floor(v.y + .55), low = floor + work.from();
        List<Section.Cell> columns = new ArrayList<>();
        for (List<Section.Cell> layer : Section.layers(v.x, low, v.z, (float) (v.yaw + v.def.slots().get(at).yaw()), start, reach, work.width())) {
            for (Section.Cell c : layer) if (low + work.height() <= floor || clear(v, c)) columns.add(c);
        }
        if (work.width() == 1 && !columns.isEmpty()) { // una hilera, sin esquinas sueltas: dos tuberías en diagonal no se unen
            Section.Cell c = columns.getFirst();
            columns.clear();
            if (v.laid != null && Math.abs(v.laid.getX() - c.x()) == 1 && Math.abs(v.laid.getZ() - c.z()) == 1) columns.add(new Section.Cell(v.laid.getX(), low, c.z()));
            columns.add(c);
        }
        List<Block> out = new ArrayList<>();
        for (Section.Cell c : columns) {
            if (!w.isChunkLoaded(c.x() >> 4, c.z() >> 4)) continue;
            for (int i = 0; i < work.height(); i++) {
                int y = work.swap() ? low + work.height() - 1 - i : low + i;
                if (y >= w.getMinHeight() && y < w.getMaxHeight()) out.add(w.getBlockAt(c.x(), y, c.z()));
            }
        }
        return out;
    }

    /** Si esa columna no pisa a la propia máquina. */
    private static boolean clear(Vehicle v, Section.Cell c) {
        double rad = Math.toRadians(v.yaw), most = v.def.length() / 2 + .02;
        double near = Double.MAX_VALUE, far = -near;
        for (int i = 0; i < 4; i++) {
            double along = -Math.sin(rad) * (c.x() + (i & 1) - v.x) + Math.cos(rad) * (c.z() + (i >> 1) - v.z);
            near = Math.min(near, along);
            far = Math.max(far, along);
        }
        return near >= most || far <= -most;
    }

    /** Las celdas de un pilote: un cuadrado delante de la ranura, capa a capa hacia abajo. */
    private static ArrayDeque<Block> pile(World w, Vehicle v, SlotType at, Work work) {
        double rad = Math.toRadians(v.yaw + v.def.slots().get(at).yaw()), d = v.def.length() / 2 + work.width() / 2.0 + .3, corner = (work.width() - 1) / 2.0;
        int x0 = (int) Math.floor(v.x - Math.sin(rad) * d - corner), z0 = (int) Math.floor(v.z + Math.cos(rad) * d - corner), low = (int) Math.floor(v.y + .55) + work.from();
        ArrayDeque<Block> out = new ArrayDeque<>();
        for (int y = low + work.height() - 1; y >= Math.max(low, w.getMinHeight()); y--) {
            for (int x = x0; x < x0 + work.width(); x++) for (int z = z0; z < z0 + work.width(); z++) {
                if (w.isChunkLoaded(x >> 4, z >> 4)) out.add(w.getBlockAt(x, y, z));
            }
        }
        return out;
    }

    /** Con losas, el escalón entre una fila y la siguiente se hace en dos: media losa sobre la de abajo. */
    private void ramp(Vehicle v, Player p, Block b, int now) {
        if (!(b.getBlockData() instanceof Slab)) return;
        double rad = Math.toRadians(v.yaw);
        BlockFace along = Math.abs(Math.sin(rad)) > Math.abs(Math.cos(rad)) ? BlockFace.EAST : BlockFace.SOUTH;
        for (BlockFace f : new BlockFace[] {along, along.getOppositeFace()}) {
            Block low = b.getRelative(f), high = low.getRelative(BlockFace.UP);
            if (Groundwork.open(low) && paved(low.getRelative(BlockFace.DOWN), b.getType())) half(v, p, low, now);
            if (paved(high, b.getType()) && Groundwork.open(b.getRelative(BlockFace.UP))) half(v, p, b.getRelative(BlockFace.UP), now);
        }
    }

    private static boolean paved(Block b, Material like) {
        return b.getType() == like && b.getBlockData() instanceof Slab s && s.getType() == Slab.Type.DOUBLE;
    }

    /** Si no queda material o no lo dejan, se queda el escalón: no es motivo para parar. */
    private void half(Vehicle v, Player p, Block b, int now) {
        String status = v.status;
        if (where(v) >= 0 && !v.refused.contains(b) && !taken(v, b) && !put(v, p, b, now, 1)) {
            if (v.status.equals("protected")) v.refused.add(b);
            v.behind = false;
        }
        v.status = status;
    }

    private boolean put(Vehicle v, Player p, Block b, int now) { return put(v, p, b, now, 1); }

    /** Pone uno, y antes pica lo que haya. Si no puede, deja dicho por qué en el estado. {@code each}: con 2, la losa va entera. */
    private boolean put(Vehicle v, Player p, Block b, int now, int each) {
        boolean dig = !Groundwork.open(b) && !b.isLiquid();
        float hard = b.getType().getHardness();
        double mul = v.stats().mul("dig-energy");
        long cost = DigMath.energy(1, mul) + (dig ? DigMath.energy(hard, mul) : 0);
        if (v.energy < cost) return stop(v, now, "no_energy");
        if (dig && !Protection.canPlace(p, List.of(b), null)) return stop(v, now, "protected");
        if (dig && !service.digger().breakBlock(v, b, p, hard)) return stop(v, now, v.status.equals("laying") ? "on" : v.status);
        int from = where(v); // al picar pudo moverse
        ItemStack one = v.cargo().get(from).asOne();
        BlockState before = b.getState();
        BlockData data = one.getType().createBlockData();
        if (each == 2 && data instanceof Slab s) s.setType(Slab.Type.DOUBLE);
        if (data instanceof Waterlogged wet) wet.setWaterlogged(b.getType() == Material.WATER);
        if (data instanceof Leaves l) l.setPersistent(true);
        b.setBlockData(data, false); // el evento espera verlo ya puesto; los vecinos se enteran si nadie lo cancela
        BlockPlaceEvent e = new BlockPlaceEvent(b, before, b.getRelative(BlockFace.DOWN), one, p, true, EquipmentSlot.HAND);
        if (!e.callEvent() || !e.canBuild()) {
            before.update(true, false);
            return stop(v, now, "protected");
        }
        if (each == 1) v.cargo().extract(from, 1, false);
        else take(v, one.getType(), each);
        service.placed(v);
        if (b.getType() != Material.BARRIER && b.getBlockData().equals(data)) { // ponerlo igual no avisaría a nadie
            before.update(true, false);
            b.setBlockData(data, true);
        }
        b.getWorld().playSound(b.getLocation(), data.getSoundGroup().getPlaceSound(), .6f, .8f);
        v.energy -= cost;
        v.ground -= 1;
        return true;
    }

    private static boolean stop(Vehicle v, int now, String why) {
        v.status = why;
        if (why.equals("protected")) return false;
        v.behind = true;
        v.retryAt = now + 10;
        return false;
    }

    // --- Verter ---

    /** Un tick de manguera: llena desde el fondo el hueco al que apunta, sin pasar de la altura a la que apuntaba al pulsar. */
    int pour(World w, Vehicle v, Player p, int now, int allowed) {
        ModuleDef tool = v.module(SlotType.TOOL);
        Work work = tool.work();
        v.status = "on";
        if (now < v.retryAt) {
            v.status = "pouring";
            return 0;
        }
        v.laying = v.laying != null && where(v) < 0 ? null : v.laying;
        if (!choose(v, work, now)) return 0;
        fill(v, tool);
        int done = 0;
        boolean refused = false;
        for (Block b : hollow(v, work)) {
            refused |= v.refused.contains(b);
            if (v.refused.contains(b) || !wanted(v, b, work)) continue;
            v.status = "pouring";
            if (v.ground < 1 || done >= allowed) return done;
            if (!put(v, p, b, now)) {
                if (!refuse(v, b)) return done;
                refused = true;
                continue;
            }
            done++;
            if (where(v) < 0) return done;
        }
        if (refused) v.status = "protected";
        return done;
    }

    /** Lo que llenaría un líquido que cae donde mira el piloto, de abajo arriba. */
    private static List<Block> hollow(Vehicle v, Work work) {
        Block start = Groundwork.open(v.aim) || v.aim.isLiquid() ? v.aim : v.aim.getRelative(v.aimFace);
        if (v.level == null) {
            v.level = start.getY();
            v.pool = null;
        }
        List<Block> out = new ArrayList<>();
        if (start.getY() > v.level) return out;
        boolean fresh = v.pool == null || !within(v.pool, start, 0);
        if (fresh) v.pool = new int[] {start.getX(), start.getZ(), start.getX(), start.getZ()};
        Set<Block> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Block> next = new ArrayDeque<>(seen);
        for (Block b; (b = next.poll()) != null; ) {
            if (!Groundwork.open(b) && !b.isLiquid() || Digger.under(v, b.getX(), b.getZ()) && b.getY() >= v.y - 1) continue;
            if (fresh && !within(v.pool, b, work.width())) continue; // creció por el otro lado mientras esperaba
            v.pool = new int[] {Math.min(v.pool[0], b.getX()), Math.min(v.pool[1], b.getZ()), Math.max(v.pool[2], b.getX()), Math.max(v.pool[3], b.getZ())};
            out.add(b);
            for (BlockFace f : new BlockFace[] {BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                Block o = b.getRelative(f);
                if (within(v.pool, o, fresh ? work.width() : 0) && start.getY() - o.getY() < work.height()
                        && o.getY() >= o.getWorld().getMinHeight() && o.getWorld().isChunkLoaded(o.getX() >> 4, o.getZ() >> 4) && seen.add(o)) next.add(o);
            }
        }
        Collections.reverse(out); // lo más lejano antes: si no, lo recién vertido cortaría el paso al resto
        out.sort(Comparator.comparingInt(Block::getY));
        return out;
    }

    /** Si está en ese rectángulo o, con {@code most}, si creciendo hasta él no pasa de ese lado. */
    private static boolean within(int[] r, Block b, int most) {
        if (most == 0) return b.getX() >= r[0] && b.getZ() >= r[1] && b.getX() <= r[2] && b.getZ() <= r[3];
        return Math.max(r[2], b.getX()) - Math.min(r[0], b.getX()) < most && Math.max(r[3], b.getZ()) - Math.min(r[1], b.getZ()) < most;
    }

    // --- Amasar ---

    /** Una mezcla cada poco: todo pasa dentro de la bodega, en la misma fila de la base. */
    void mix(World w, Vehicle v, SlotType at, int now) {
        ModuleDef tool = v.module(at);
        Work.Mix mix = tool.work().mix();
        int every = Math.max(1, (int) Math.round(20 * mix.amount() / Math.max(.1, tool.stat("rate", 1))));
        if (now % every != 0) return;
        int dye = -1;
        for (int i = 0; i < v.cargo().size() && dye < 0; i++) {
            ItemStack s = v.cargo().get(i);
            if (!s.isEmpty() && !s.hasItemMeta() && tool.work().convert().containsKey(s.getType())) dye = i;
        }
        long cost = (long) (tool.stat("drain", 0) * every);
        if (dye < 0 || !enough(v, mix, v.cargo().get(dye).getType())) v.status = "no_mix";
        else if (v.mB < mix.water() && !(mix.fluid().equals(WATER) && bucket(v)) || mix.water() > 0 && !mix.fluid().equals(v.fluid)) v.status = mix.fluid().equals(WATER) ? "no_water" : "no_liquid";
        else if (v.mB < mix.water()) v.status = "mixing"; // el cubo no bastó: el siguiente, en la próxima
        else if (v.energy < cost) v.status = "no_energy";
        else {
            ItemStack out = new ItemStack(tool.work().convert().get(v.cargo().get(dye).getType()), mix.amount());
            if (v.cargo().insert(out, true) < out.getAmount()) {
                v.status = "full";
                return;
            }
            v.cargo().extract(dye, 1, false);
            mix.with().forEach((m, n) -> take(v, m, n));
            v.cargo().insert(out, false);
            v.mB -= mix.water();
            if (v.mB == 0) v.fluid = null;
            v.energy -= cost;
            v.status = "mixing";
            service.changed(v);
            w.playSound(v.body.root().getLocation(), Sound.BLOCK_GRAVEL_STEP, 1, .6f);
            w.spawnParticle(Particle.CLOUD, v.x, v.y + v.def.height(), v.z, 2, .3, .1, .3, .01);
        }
    }

    /** Si está todo, contando el que hace de tinte: la grava del asfalto es las dos cosas. */
    private static boolean enough(Vehicle v, Work.Mix mix, Material dye) {
        return mix.with().entrySet().stream().allMatch(e -> count(v, e.getKey()) >= e.getValue() + (e.getKey() == dye ? 1 : 0));
    }

    /** Vacía en el depósito un cubo de agua de la bodega. */
    private static boolean bucket(Vehicle v) {
        if (v.fluid != null && !v.fluid.equals(WATER) || v.tank() - v.mB < BUCKET) return false;
        for (int i = 0; i < v.cargo().size(); i++) {
            ItemStack s = v.cargo().get(i);
            if (s.getType() != Material.WATER_BUCKET || s.hasItemMeta()) continue;
            v.cargo().extract(i, 1, false);
            v.cargo().insert(new ItemStack(Material.BUCKET), false); // cabe: el lleno no se apila y acaba de dejar su sitio
            v.fluid = WATER;
            v.mB += BUCKET;
            return true;
        }
        return false;
    }

    private static int count(Vehicle v, Material m) {
        int n = 0;
        for (int i = 0; i < v.cargo().size(); i++) if (plain(v.cargo().get(i), m)) n += v.cargo().get(i).getAmount();
        return n;
    }

    private static void take(Vehicle v, Material m, int amount) {
        for (int i = 0; i < v.cargo().size() && amount > 0; i++) {
            if (!plain(v.cargo().get(i), m)) continue;
            int n = Math.min(amount, v.cargo().get(i).getAmount());
            v.cargo().extract(i, n, false);
            amount -= n;
        }
    }

    private static boolean plain(ItemStack s, Material m) { return s.getType() == m && !s.hasItemMeta(); }
}
