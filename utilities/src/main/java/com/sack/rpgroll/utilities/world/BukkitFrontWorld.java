package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Beehive;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** {@link FrontWorld} de verdad. Hay que registrarlo como listener. */
public final class BukkitFrontWorld extends BukkitWorldAccess implements FrontWorld, Listener {
    private final Map<String, ItemStack> tools = new HashMap<>();
    private final Map<String, Boolean> placeable = new HashMap<>();
    /** Si el último abono hizo crecer algo; null si no cambió ningún bloque. */
    private Boolean fertilized;
    /** Mientras se rompe un bloque, su centro: lo que caiga cerca es de la máquina. */
    private Location capturing;
    private final List<ItemStack> captured = new ArrayList<>();

    /** @param signal si a esa pieza le llega una señal por un cable de señales */
    public BukkitFrontWorld(Predicate<BlockPos> signal) {
        super(signal);
    }

    /** La redstone del juego, sin cargar ningún chunk. */
    public static boolean vanilla(BlockPos p) {
        return BukkitWorldAccess.vanilla(p);
    }

    private ItemStack tool(String material) {
        return tools.computeIfAbsent(material, m -> new ItemStack(Material.valueOf(m)));
    }

    @Override public Kind kind(BlockPos p, String tool) {
        Block b = block(p);
        Material type = b.getType();
        if (type.isAir() || b.isLiquid()) return Kind.EMPTY;
        return type.getHardness() < 0 || b.getState(false) instanceof TileState || !b.isPreferredTool(tool(tool))
                ? Kind.SPECIAL : Kind.BLOCK;
    }

    @Override public String material(BlockPos p) {
        return block(p).getType().name();
    }

    @Override public List<ItemStack> drops(UUID owner, BlockPos p, String tool) {
        return block(p).getDrops(tool(tool), Bukkit.getPlayer(owner)).stream().filter(s -> !s.isEmpty()).toList();
    }

    @Override public Broken breakBlock(UUID owner, BlockPos p, String tool) {
        Block b = block(p);
        capturing = b.getLocation().add(0.5, 0.5, 0.5);
        captured.clear();
        try {
            MachineBreakEvent e = new MachineBreakEvent(b, Bukkit.getPlayer(owner), tool(tool), -1);
            if (!e.callEvent()) return null;
            b.setType(b.getBlockData() instanceof Waterlogged w && w.isWaterlogged() ? Material.WATER : Material.AIR, true);
            return new Broken(e.isDropItems(), List.copyOf(captured));
        } finally {
            capturing = null;
            captured.clear();
        }
    }

    /** Lo que suelta el bloque que se rompe, o lo que se cae con él, no llega al suelo. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onFertilize(BlockFertilizeEvent e) {
        fertilized = !e.isCancelled();
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent e) {
        if (capturing == null || !e.getLocation().getWorld().equals(capturing.getWorld())
                || e.getLocation().distanceSquared(capturing) > 4) {
            return;
        }
        captured.add(e.getEntity().getItemStack().clone());
        e.setCancelled(true);
    }

    @Override public void spill(BlockPos p, List<ItemStack> left) {
        Location at = block(p).getLocation().add(0.5, 0.5, 0.5);
        left.forEach(s -> at.getWorld().dropItem(at, s));
    }

    @Override public boolean placeable(String material) {
        return placeable.computeIfAbsent(material, m -> {
            Material type = Material.getMaterial(m);
            if (type == null || !type.isBlock() || !type.isItem() || type.isAir()) return false;
            BlockData data = type.createBlockData();
            // Bisected también son las escaleras y las trampillas, que ocupan un solo bloque; un tallo alto, no
            boolean two = data instanceof Bisected && !(data instanceof Stairs) && !(data instanceof TrapDoor);
            return !two && !(data.createBlockState() instanceof TileState);
        });
    }

    @Override public boolean fits(BlockPos p, String material) {
        Block b = block(p);
        Material type = Material.getMaterial(material);
        if (!b.isReplaceable() || b.getType() == type) return false;
        BlockData data = data(b, type);
        return b.canPlace(data) && (!type.isCollidable()
                || b.getWorld().getNearbyEntities(BoundingBox.of(b), e -> e instanceof LivingEntity).isEmpty());
    }

    private static BlockData data(Block at, Material type) {
        BlockData data = type.createBlockData();
        if (data instanceof Waterlogged w) w.setWaterlogged(at.getType() == Material.WATER);
        if (data instanceof Leaves l) l.setPersistent(true); // como las que pone un jugador: no se caen
        return data;
    }

    @Override public boolean place(UUID owner, BlockPos p, BlockPos against, ItemStack item) {
        Block b = block(p);
        Player player = Bukkit.getPlayer(owner);
        BlockState before = b.getState();
        BlockData data = data(b, item.getType());
        b.setBlockData(data, false); // el evento espera verlo ya puesto; los vecinos se enteran si nadie lo cancela
        BlockPlaceEvent e = new BlockPlaceEvent(b, before, block(against), item, player, true, EquipmentSlot.HAND);
        if (!e.callEvent() || !e.canBuild()) {
            before.update(true, false);
            return false;
        }
        if (b.getBlockData().equals(data)) { // ponerlo igual no avisaría a nadie
            before.update(true, false);
            b.setBlockData(data, true);
        }
        return true;
    }

    @Override public boolean airAbove(BlockPos p) {
        return block(p).getRelative(BlockFace.UP).getType().isAir();
    }

    @Override public int honey(BlockPos p) {
        return block(p).getBlockData() instanceof Beehive h ? h.getHoneyLevel() : 0;
    }

    @Override public boolean change(UUID owner, BlockPos p, String to) {
        Block b = block(p);
        BlockData data = Material.valueOf(to).createBlockData();
        b.getBlockData().copyTo(data);
        return set(owner, b, data);
    }

    @Override public boolean emptyHive(UUID owner, BlockPos p) {
        Block b = block(p);
        Beehive hive = (Beehive) b.getBlockData();
        hive.setHoneyLevel(0);
        return set(owner, b, hive);
    }

    private static boolean set(UUID owner, Block b, BlockData data) {
        if (!new EntityChangeBlockEvent(Bukkit.getPlayer(owner), b, data).callEvent()) return false;
        b.setBlockData(data, true);
        return true;
    }

    @Override public boolean boneMeal(BlockPos p) {
        Block b = block(p);
        boolean sapling = Tag.SAPLINGS.isTagged(b.getType()); // gasta el polvo también cuando no prende
        fertilized = null;
        boolean said = b.applyBoneMeal(BlockFace.UP);
        // Paper 26.1 dice que no aunque el cultivo crezca: manda el evento, que solo sale si algo cambió
        return fertilized != null ? fertilized : said || sapling;
    }

    @Override public boolean water(BlockPos p) {
        Block b = block(p);
        return b.getType() == Material.WATER && b.getBlockData() instanceof Levelled l && l.getLevel() == 0;
    }
}
