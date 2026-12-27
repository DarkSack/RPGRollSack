package com.sack.rpgroll.utilities.chest;

import com.google.gson.Gson;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.Lootable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Los cofres de verdad: normales, trampa y de cobre, los barriles, las shulkers y los contenedores de otros plugins. Se leen vivos, sin copiar el bloque: lo que se escribe
 * queda en él, la marca también.
 */
public final class BukkitChestWorld implements ChestWorld {
    private static final NamespacedKey MARK = new NamespacedKey("rpgroll_utilities", "chest");
    private static final NamespacedKey MARKED = new NamespacedKey("rpgroll_utilities", "chests");
    private static final Gson GSON = new Gson();
    /** Los del juego, para no preguntar a otros plugins por ellos. */
    private static final Set<Material> OURS = EnumSet.noneOf(Material.class);
    /** Si la Lib conoce los contenedores de otros plugins (1.1.19). */
    public static final boolean CUSTOM_CHESTS = present();
    private static final CustomChests CUSTOM = CUSTOM_CHESTS ? new CustomChests() : null;

    static {
        for (Material m : Material.values()) {
            String n = m.name();
            if (n.startsWith("LEGACY_")) continue;
            if (n.endsWith("CHEST") && m != Material.ENDER_CHEST || n.endsWith("SHULKER_BOX") || m == Material.BARREL) OURS.add(m);
        }
    }

    private static boolean present() {
        try {
            Class.forName("com.sack.rpgroll.common.block.ItemContainers", false, BukkitChestWorld.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static Block block(BlockPos p) {
        return Bukkit.getWorld(p.world()).getBlockAt(p.x(), p.y(), p.z());
    }

    /** Null si ahí no hay un cofre, un barril ni una shulker. */
    static Container container(Block b) {
        return switch (b.getState(false)) {
            case Chest c -> c;
            case Barrel c -> c;
            case ShulkerBox c -> c;
            default -> null;
        };
    }

    private static boolean custom(Block b) {
        return CUSTOM != null && !OURS.contains(b.getType()) && CUSTOM.is(b);
    }

    /** Lo mismo sin cargar su chunk: si no lo está, no. */
    public static boolean isChest(BlockPos p) {
        World w = Bukkit.getWorld(p.world());
        return w != null && w.isChunkLoaded(p.x() >> 4, p.z() >> 4) && isChest(w.getBlockAt(p.x(), p.y(), p.z()));
    }

    /** Si es un contenedor de los que usan las tuberías. */
    public static boolean isChest(Block b) {
        return container(b) != null || custom(b);
    }

    /** Si ese jugador puede usarlo por una tubería: uno del juego, si puede romperlo; de otro plugin, si lo dice él. */
    public static boolean mayUse(Player p, Block b) {
        return custom(b) ? CUSTOM.may(b, p) : Protection.canBreak(p, b);
    }

    private static Inventory inventory(BlockPos half) {
        Container c = container(block(half));
        return c instanceof Chest chest ? chest.getBlockInventory() : c.getInventory();
    }

    /** Lo mismo; su chunk tiene que estar cargado. */
    public static boolean mayUse(Player p, BlockPos at) {
        return mayUse(p, block(at));
    }

    @Override public boolean loaded(ChunkKey k) {
        World w = Bukkit.getWorld(k.world());
        return w != null && w.isChunkLoaded(k.cx(), k.cz());
    }

    @Override public boolean autosaves(String world) {
        World w = Bukkit.getWorld(world);
        return w != null && w.isAutoSave();
    }

    @Override public Kind kind(BlockPos p) {
        if (!loaded(p.chunk())) return Kind.NONE;
        Container c = container(block(p));
        if (c == null) return custom(block(p)) ? Kind.CHEST : Kind.NONE;
        if (c.isLocked()) return Kind.LOCKED;
        return c instanceof Lootable l && l.hasLootTable() ? Kind.LOOT : Kind.CHEST;
    }

    @Override public boolean custom(BlockPos p) {
        return CUSTOM != null && loaded(p.chunk()) && custom(block(p));
    }

    @Override public boolean marks(BlockPos p) {
        return !custom(p) || CUSTOM.data(block(p)) != null;
    }

    /** Como en el juego: una shulker no entra en otra. */
    @Override public boolean takes(BlockPos p, ItemStack s) {
        return !s.getType().name().endsWith("SHULKER_BOX") || !block(p).getType().name().endsWith("SHULKER_BOX");
    }

    @Override public int push(BlockPos p, ItemStack s, boolean simulate) {
        return CUSTOM.insert(block(p), s, simulate);
    }

    @Override public int pull(BlockPos p, int slot, int amount) {
        return CUSTOM.take(block(p), slot, amount);
    }

    @Override public List<BlockPos> halves(BlockPos p) {
        Block b = block(p);
        if (custom(b)) return List.of(BlockPos.of(CUSTOM.anchor(b)));
        // Por el estado del bloque: pedirle al juego el inventario doble cuesta diez veces más y se pregunta sin parar.
        if (!(b.getBlockData() instanceof org.bukkit.block.data.type.Chest c) || c.getType() == Type.SINGLE) return List.of(p);
        boolean first = c.getType() == Type.RIGHT; // la que el juego enseña arriba
        int turn = first ? -1 : 1;
        BlockPos other = new BlockPos(p.world(), p.x() - turn * c.getFacing().getModZ(), p.y(), p.z() + turn * c.getFacing().getModX());
        if (loaded(other.chunk()) && !(block(other).getBlockData() instanceof org.bukkit.block.data.type.Chest o
                && o.getMaterial() == c.getMaterial() && o.getFacing() == c.getFacing() && o.getType() != c.getType() && o.getType() != Type.SINGLE)) {
            return List.of(p); // un comando dejó media
        }
        return first ? List.of(p, other) : List.of(other, p);
    }

    @Override public ItemStack[] read(BlockPos half) {
        return custom(half) ? CUSTOM.contents(block(half)) : inventory(half).getContents();
    }

    @Override public void write(BlockPos half, int slot, ItemStack s) {
        inventory(half).setItem(slot, s);
    }

    @Override public String mark(BlockPos half) {
        PersistentDataContainer d = markData(half);
        return d == null ? null : d.get(MARK, PersistentDataType.STRING);
    }

    private PersistentDataContainer markData(BlockPos half) {
        if (custom(half)) return CUSTOM.data(block(half));
        Container c = container(block(half));
        return c == null ? null : c.getPersistentDataContainer();
    }

    @Override public void mark(BlockPos half, String s) {
        PersistentDataContainer d = markData(half);
        if (d == null) return;
        d.set(MARK, PersistentDataType.STRING, s);
        if (custom(half)) return;
        Inventory i = inventory(half);
        i.setItem(0, i.getItem(0)); // avisa al juego de que el bloque cambió: sin esto podría no guardarlo
    }

    @Override public Set<BlockPos> marked(ChunkKey k) {
        String json = data(k).get(MARKED, PersistentDataType.STRING);
        Set<BlockPos> out = new HashSet<>();
        if (json == null) return out;
        for (int[] p : GSON.fromJson(json, int[][].class)) out.add(new BlockPos(k.world(), p[0], p[1], p[2]));
        return out;
    }

    @Override public void marked(ChunkKey k, Set<BlockPos> all) {
        if (all.isEmpty()) {
            data(k).remove(MARKED);
        } else {
            data(k).set(MARKED, PersistentDataType.STRING,
                    GSON.toJson(all.stream().map(p -> new int[]{p.x(), p.y(), p.z()}).toArray(int[][]::new)));
        }
    }

    private static PersistentDataContainer data(ChunkKey k) {
        Chunk c = Bukkit.getWorld(k.world()).getChunkAt(k.cx(), k.cz());
        return c.getPersistentDataContainer();
    }

    @Override public void drop(BlockPos at, ItemStack s) {
        World w = Bukkit.getWorld(at.world());
        w.dropItemNaturally(new Location(w, at.x() + 0.5, at.y() + 1, at.z() + 0.5), s);
    }
}
