package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.vehicles.gui.RollerMenu;
import com.sack.rpgroll.vehicles.vehicle.Marks;
import com.sack.rpgroll.vehicles.vehicle.Roller;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;

/** Lo pintado se va con su suelo; y el rodillo de mano. */
final class RoadListener implements Listener {
    private final Plugin plugin;
    private final VehicleService service;
    private final Roller roller;
    private final LangManager lang;

    RoadListener(Plugin plugin, VehicleService service, Roller roller, LangManager lang) {
        this.plugin = plugin;
        this.service = service;
        this.roller = roller;
        this.lang = lang;
    }

    /** Al acabar el tick se mira si el suelo sigue ahí: el evento llega antes de que cambie. */
    private void later(Collection<Block> blocks) {
        List<Block> floors = blocks.stream().filter(b -> service.marks().paves(b.getType())).toList();
        if (!floors.isEmpty()) Bukkit.getScheduler().runTask(plugin, () -> floors.forEach(service.marks()::check));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { later(List.of(e.getBlock())); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { later(List.copyOf(e.blockList())); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent e) { later(List.copyOf(e.blockList())); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent e) { later(e.getBlocks()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent e) { later(e.getBlocks()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent e) { later(List.of(e.getBlock())); }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) { service.marks().loaded(e.getEntities()); }

    // --- El rodillo ---

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (!e.getAction().isRightClick() || !Roller.is(e.getItem())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || p.isInsideVehicle()) return;
        Block b = e.getClickedBlock();
        if (b == null || p.isSneaking()) {
            new RollerMenu(p, roller, lang).open();
            return;
        }
        if (e.getBlockFace() != BlockFace.UP) return;
        String no = work(p, b, e.getItem());
        if (no != null) lang.send(p, no);
    }

    /** Pinta o borra ahí. Devuelve por qué no, o null. */
    private String work(Player p, Block b, ItemStack item) {
        if (!p.hasPermission("rpgvehicles.use")) return "drive.denied";
        Marks marks = service.marks();
        Marks.Stamp stamp = Roller.stamp(item);
        float yaw = Math.round(p.getYaw() / 90) * 90;
        if (stamp == null) {
            if (!Protection.canPlace(p, List.of(b), null)) return "place.protected";
            if (!marks.erase(b)) return "roller.nothing";
        } else {
            String no = marks.refuse(b, yaw, stamp);
            if (no != null) return no;
            if (!Protection.canPlace(p, Marks.cells(b, yaw, stamp), null)) return "place.protected";
            Marks.Paint paint = Roller.paint(item);
            if (p.getGameMode() != GameMode.CREATIVE) {
                ItemStack dye = new ItemStack(paint.dye);
                if (!p.getInventory().containsAtLeast(dye, stamp.dye)) return "roller.dye";
                p.getInventory().removeItem(new ItemStack(paint.dye, stamp.dye));
            }
            marks.stamp(b, yaw, stamp, paint.rgb);
        }
        p.swingMainHand();
        b.getWorld().playSound(b.getLocation(), Sound.ITEM_BRUSH_BRUSHING_GENERIC, .8f, 1.2f);
        return null;
    }
}
