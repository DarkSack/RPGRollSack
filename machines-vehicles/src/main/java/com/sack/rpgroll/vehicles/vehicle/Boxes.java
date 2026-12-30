package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.Mover;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.PistonHead;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Horquillas y ganchos: levantan un cofre con lo de dentro, un cubo de bloques o una máquina entera, y lo posan en otro sitio. Mientras
 * tanto, los bloques son ítems de la bodega que nadie puede sacar: así viajan, se guardan y se cuadran tras un corte como cualquier cosa
 * picada. La máquina colgada sigue siendo ella misma: solo cambia de sitio.
 */
final class Boxes {
    private static final NamespacedKey LIFTED = new NamespacedKey("rpgroll_vehicles", "lifted"), DATA = new NamespacedKey("rpgroll_vehicles", "data"), OFFSET = new NamespacedKey("rpgroll_vehicles", "offset");
    private static final long BOX = 500, BLOCK = 100, VEHICLE = 2000;
    /** Un cofre lleno de libros puede pesar más de lo que cabe en una fila. */
    private static final int HEAVIEST = 1_000_000;
    private static final BlockFace[] FACES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static ItemStack silk;

    /** Un bloque levantado: cómo era y dónde iba respecto al de abajo del que se cogió. */
    record Held(Material type, BlockData data, int x, int y, int z) {
        /** El juego no pinta los cofres como bloque suelto, sí como ítem. */
        boolean box() { return data == null; }
    }

    private final VehicleService service;
    private final Arms arms;

    Boxes(VehicleService service, Arms arms) {
        this.service = service;
        this.arms = arms;
    }

    /** Si ese ítem es un bloque levantado: no se saca, no se vuelca y no va al muelle. */
    static boolean lifted(ItemStack s) {
        return !s.isEmpty() && s.hasItemMeta() && s.getPersistentDataContainer().has(LIFTED, PersistentDataType.BYTE);
    }

    /** Lo que hay levantado en esa bodega. */
    static List<Held> held(Vehicle v) {
        List<Held> out = new ArrayList<>();
        for (int i = 0; i < v.cargo().size(); i++) if (lifted(v.cargo().get(i))) out.add(read(v.cargo().get(i)));
        return out;
    }

    private static Held read(ItemStack s) {
        String data = s.getPersistentDataContainer().get(DATA, PersistentDataType.STRING);
        int[] at = s.getPersistentDataContainer().getOrDefault(OFFSET, PersistentDataType.INTEGER_ARRAY, new int[3]);
        return new Held(s.getType(), data == null ? null : Bukkit.createBlockData(data), at[0], at[1], at[2]);
    }

    /** Lo alto que es lo levantado. */
    static int tall(Vehicle v) {
        return v.held.stream().mapToInt(Held::y).max().orElse(-1) + 1;
    }

    // --- Levantar ---

    /** Levanta lo que tiene debajo: la máquina, el cofre o los bloques. */
    void lift(World w, Vehicle v, Player p, Work work, int now) {
        if (v.unloadTo != null) {
            hoist(w, v, p, now);
            return;
        }
        Block aim = v.aim;
        service.settle(aim.getChunk());
        double hardness = v.module(SlotType.TOOL).stat("hardness", 5);
        List<Block> blocks = work.load() == 0 ? List.of(aim) : cube(aim, work.load(), hardness);
        for (Block b : blocks) service.settle(b.getChunk());
        Map<Block, ItemStack> items = new LinkedHashMap<>();
        long cost = 0;
        Block base = blocks.stream().min(java.util.Comparator.comparingInt(Block::getY)).orElse(aim);
        String no = null;
        for (Block b : blocks) {
            Container box = arms.box(b);
            if (box == null && (work.load() == 0 || !movable(b, hardness))) continue;
            if (box != null && (!Arms.opens(p, box) || Arrays.stream(inside(box).getContents()).anyMatch(s -> s != null && lifted(s)))) no = "locked";
            else if (!Protection.canBreak(p, b)) no = "protected";
            if (no != null) break;
            items.put(b, item(b, box != null, new int[] {b.getX() - aim.getX(), b.getY() - base.getY(), b.getZ() - aim.getZ()}));
            cost += box != null ? BOX : BLOCK;
        }
        int room = 0;
        for (int i = 0; i < v.cargo().size(); i++) if (v.cargo().get(i).isEmpty()) room++;
        Map<Block, byte[]> bytes = new LinkedHashMap<>();
        items.forEach((b, s) -> bytes.put(b, s.serializeAsBytes()));
        if (no == null) no = items.isEmpty() ? work.load() == 0 ? "no_box" : "no_load" : v.energy < cost ? "no_energy" : bytes.values().stream().anyMatch(b -> b.length > HEAVIEST) ? "too_heavy" : room < items.size() ? "full" : null;
        // Lo último: quien oye este aviso da el bloque por roto
        for (Block b : no == null ? List.copyOf(items.keySet()) : List.<Block>of()) {
            MachineBreakEvent e = new MachineBreakEvent(b, p, new ItemStack(Material.IRON_AXE), -1);
            if (!e.callEvent()) {
                no = "protected";
                break;
            }
            Container box = arms.box(b);
            if (b.getType() != items.get(b).getType()) items.remove(b); // otro plugin lo quitó
            else if (!e.isDropItems() && (box == null || inside(box).isEmpty())) { // o dio su propio objeto: llevárselo también lo duplicaría
                b.setType(Material.AIR);
                items.remove(b);
            } else if (box != null) { // o le sacó algo
                items.put(b, item(b, true, new int[] {b.getX() - aim.getX(), b.getY() - base.getY(), b.getZ() - aim.getZ()}));
                bytes.put(b, items.get(b).serializeAsBytes());
            }
        }
        if (no != null) {
            Arms.end(v, now, no);
            return;
        }
        // Quitar todos antes de avisar a los vecinos: si no, la arena de arriba echaría a caer y estaría dos veces
        for (Block b : items.keySet()) {
            if (b.getState(false) instanceof Container still) { // quien lo tuviera abierto podría seguir sacando de un cofre que ya no está
                for (HumanEntity h : List.copyOf(still.getInventory().getViewers())) h.closeInventory();
                inside(still).clear();
            }
            b.setType(b.getBlockData() instanceof Waterlogged l && l.isWaterlogged() ? Material.WATER : Material.LIGHT, false);
        }
        for (Map.Entry<Block, ItemStack> e : items.entrySet()) {
            if (e.getKey().getType() == Material.LIGHT) e.getKey().setType(Material.AIR, true);
            v.cargo().insert(e.getValue(), false);
            service.lifted(v, e.getKey(), e.getValue().getType().name(), bytes.get(e.getKey()));
        }
        v.energy -= cost;
        refresh(v);
        w.playSound(aim.getLocation(), Sound.BLOCK_PISTON_EXTEND, .8f, .7f);
        Arms.end(v, now, null);
    }

    /** Vuelve a mirar en la bodega lo que lleva levantado, y a pintarlo. */
    static void refresh(Vehicle v) {
        v.held = held(v);
        if (v.body != null) v.body.dress();
    }

    private static ItemStack item(Block b, boolean box, int[] at) {
        ItemStack out = new ItemStack(b.getType());
        out.editMeta(m -> {
            if (box) ((BlockStateMeta) m).setBlockState(b.getState());
            else m.getPersistentDataContainer().set(DATA, PersistentDataType.STRING, b.getBlockData().getAsString());
            mark(m, at);
        });
        return out;
    }

    private static void mark(ItemMeta m, int[] at) {
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(LIFTED, PersistentDataType.BYTE, (byte) 1);
        m.getPersistentDataContainer().set(OFFSET, PersistentDataType.INTEGER_ARRAY, at);
    }

    /** El cubo de ese lado que contiene a {@code b} y coge más bloques como él, sin llevarse el suelo de debajo; de un cofre, solo cofres. */
    private List<Block> cube(Block b, int side, double hardness) {
        if (!good(b, hardness)) return List.of(b); // el que se apunta manda: si ese no se puede, no coge otros
        boolean boxes = arms.box(b) != null;
        int up = 0;
        while (up < side - 1 && like(b, boxes, b.getRelative(0, up + 1, 0), hardness)) up++;
        int y = up - side + 1;
        List<Block> best = List.of();
        double least = Double.MAX_VALUE;
        for (int x = 1 - side; x <= 0; x++) for (int z = 1 - side; z <= 0; z++) {
            List<Block> in = new ArrayList<>();
            for (int dy = 0; dy < side; dy++) for (int dx = 0; dx < side; dx++) for (int dz = 0; dz < side; dz++) {
                Block c = b.getRelative(x + dx, y + dy, z + dz);
                if (like(b, boxes, c, hardness)) in.add(c);
            }
            double off = Math.abs(x + (side - 1) / 2.0) + Math.abs(z + (side - 1) / 2.0); // a igualdad, el más centrado
            if (in.size() < best.size() || in.size() == best.size() && off >= least) continue;
            best = in;
            least = off;
        }
        return best;
    }

    private boolean like(Block b, boolean boxes, Block c, double hardness) {
        return good(c, hardness) && (boxes ? arms.box(c) != null : c.getType() == b.getType());
    }

    private boolean good(Block c, double hardness) {
        World w = c.getWorld();
        return c.getY() >= w.getMinHeight() && c.getY() < w.getMaxHeight() && w.isChunkLoaded(c.getX() >> 4, c.getZ() >> 4) && (movable(c, hardness) || arms.box(c) != null);
    }

    /** Lo que se puede coger tal cual: macizo, de una pieza, y que también daría el toque de seda. */
    private boolean movable(Block b, double hardness) {
        Material m = b.getType();
        if (!m.isSolid() || !m.isItem() || m.getHardness() > hardness || service.digger().untouchable(b) || b.getState(false) instanceof TileState) return false;
        BlockData d = b.getBlockData();
        if (d instanceof Door || d instanceof Bed || d instanceof PistonHead) return false;
        if (silk == null) {
            silk = new ItemStack(Material.NETHERITE_PICKAXE);
            silk.addUnsafeEnchantment(Enchantment.SILK_TOUCH, 1);
        }
        return b.getDrops(silk).stream().anyMatch(s -> s.getType() == m);
    }

    /** Un cofre doble se levanta por mitades. */
    private static Inventory inside(Container box) {
        return box instanceof Chest c ? c.getBlockInventory() : box.getInventory();
    }

    // --- Posar ---

    /** Posa lo que lleva junto a la cara a la que apunta. */
    void put(World w, Vehicle v, Player p, int now) {
        Block b = target(v);
        if (v.hung != null) {
            lower(w, v, p, b, now);
            return;
        }
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < v.cargo().size(); i++) if (lifted(v.cargo().get(i))) slots.add(i);
        Map<Block, ItemStack> to = new LinkedHashMap<>();
        slots.sort(java.util.Comparator.comparingInt(i -> read(v.cargo().get(i)).y())); // de abajo arriba: cada uno se apoya en el de antes
        for (int i : slots) {
            ItemStack s = v.cargo().get(i).clone();
            Held h = read(s);
            to.put(b.getRelative(h.x(), h.y(), h.z()), s);
        }
        String no = null;
        for (Map.Entry<Block, ItemStack> e : to.entrySet()) {
            Block at = e.getKey();
            if (at.getY() < w.getMinHeight() || at.getY() >= w.getMaxHeight() || !w.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)) {
                no = "no_place";
                break;
            }
            service.settle(at.getChunk());
            if (!at.isEmpty() && !at.isReplaceable() || !at.canPlace(data(e.getValue(), v.yaw))) no = "no_place";
        }
        if (no == null && !to.isEmpty() && !Protection.canPlace(p, List.copyOf(to.keySet()), null)) no = "protected";
        if (no != null || to.isEmpty()) {
            Arms.end(v, now, no);
            return;
        }
        for (int i : slots) v.cargo().extract(i, 1, false);
        to.forEach((at, s) -> {
            place(at, s, data(s, v.yaw));
            service.put(v, at, s.serializeAsBytes());
        });
        refresh(v);
        w.playSound(b.getLocation(), Sound.BLOCK_WOOD_PLACE, 1, .7f);
        Arms.end(v, now, null);
    }

    /** La casilla donde se apoya lo de abajo. */
    static Block target(Vehicle v) {
        return v.aim.isReplaceable() ? v.aim : v.aim.getRelative(v.aimFace);
    }

    /** Vuelve a poner uno que el mundo no llegó a guardar; si ahí ya hay otra cosa, queda en el suelo. */
    static void restore(Block b, ItemStack item) {
        if (b.isEmpty() || b.isReplaceable()) place(b, item, data(item, 0));
        else b.getWorld().dropItem(b.getLocation().add(.5, 1, .5), item);
    }

    /** Como estaba; un cofre, de cara a la máquina. */
    private static BlockData data(ItemStack item, float yaw) {
        Held h = read(item);
        if (!h.box()) return h.data();
        BlockData data = h.type().createBlockData();
        BlockFace face = FACES[Math.floorMod(Math.round(yaw / 90), 4)];
        if (data instanceof Directional d && d.getFaces().contains(face) && !h.type().name().endsWith("SHULKER_BOX") && h.type() != Material.HOPPER) d.setFacing(face);
        return data;
    }

    private static void place(Block b, ItemStack item, BlockData data) {
        b.setBlockData(data, true);
        if (!(item.getItemMeta() instanceof BlockStateMeta m) || !m.hasBlockState()) return;
        BlockState inside = m.getBlockState().copy(b.getLocation());
        inside.setBlockData(b.getBlockData());
        inside.update(true, false);
    }

    // --- Máquinas ---

    /** Por qué no puede colgar esa máquina; null si puede. */
    String refuses(Vehicle v, Player p, Vehicle o) {
        if (!arms.allows(p, o)) return "locked";
        if (o.auto || o.body == null || o.body.pilot() != null || o.tow != null || o.towedBy != null || o.hung != null || o.hungBy != null || o.reeled != null || o.reeledBy != null || o.raised > 0) return "busy";
        return o.def.tier() > v.def.tier() || o.def.fixed() ? "too_heavy" : null;
    }

    private void hoist(World w, Vehicle v, Player p, int now) {
        Vehicle o = v.unloadTo;
        String no = o.world == null ? "aim" : refuses(v, p, o);
        if (no == null && v.energy < VEHICLE) no = "no_energy";
        if (no != null) {
            Arms.end(v, now, no);
            return;
        }
        v.energy -= VEHICLE;
        v.hung = o;
        v.hungFrom = new Location(w, o.x, o.y, o.z);
        o.hungBy = v;
        o.speed = 0;
        o.awake = true;
        w.playSound(v.body.tip(), Sound.BLOCK_CHAIN_PLACE, 1, .6f);
        Arms.end(v, now, null);
    }

    private void lower(World w, Vehicle v, Player p, Block b, int now) {
        Vehicle o = v.hung;
        double x = b.getX() + .5, z = b.getZ() + .5;
        String no = !Mover.free(w, o, x, b.getY(), z) ? "no_place" : !Protection.canPlace(p, List.of(b), null) ? "protected" : null;
        if (no == null) {
            o.x = x;
            o.y = b.getY();
            o.z = z;
            v.hungFrom = null;
            drop(v);
            w.playSound(b.getLocation(), Sound.BLOCK_ANVIL_LAND, .4f, .6f);
        }
        Arms.end(v, now, no);
    }

    /** Lleva a la colgada bajo el gancho. */
    void carry(World w, Vehicle v) {
        Vehicle o = v.hung;
        if (o.body == null || !w.getName().equals(o.world) || !v.lifts()) {
            drop(v);
            return;
        }
        Location tip = v.body.tip();
        if (!w.isChunkLoaded(tip.getBlockX() >> 4, tip.getBlockZ() >> 4)) return;
        double y = tip.getY() - o.def.height();
        if (Math.abs(o.x - tip.getX()) + Math.abs(o.y - y) + Math.abs(o.z - tip.getZ()) < .002) return;
        o.x = tip.getX();
        o.y = y;
        o.z = tip.getZ();
        o.awake = true;
        o.lastUsed = System.currentTimeMillis();
        service.changed(o);
    }

    /** La suelta donde esté: si queda en el aire, cae; si iba metida en una pared, vuelve a donde se cogió. */
    static void drop(Vehicle v) {
        Vehicle o = v.hung;
        Location from = v.hungFrom;
        v.hung = null;
        v.hungFrom = null;
        if (o == null) return;
        if (from != null && from.isWorldLoaded() && !Mover.free(from.getWorld(), o, o.x, o.y, o.z)) {
            o.x = from.getX();
            o.y = from.getY();
            o.z = from.getZ();
        }
        o.hungBy = null;
        o.fall = 0;
        o.awake = true;
    }
}
