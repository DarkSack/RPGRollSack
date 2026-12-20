package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.util.Crafted;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;

import java.util.Map;
import java.util.Set;

/** Lo que RPGRoll-Quests no cuenta por sí mismo: cosechar, fabricar y cocinar. */
public final class GoalListener implements Listener {

    /** Lo que avanza un objetivo de Quests, sin nombrarlo. */
    public interface Progress {
        void add(Player player, String type, Map<String, String> params, int amount);
    }

    /** Crecer crecen también la caña, el cactus o las algas, pero eso no es cosechar. */
    private static final Set<Material> CROPS = Set.of(Material.WHEAT, Material.CARROTS, Material.POTATOES,
            Material.BEETROOTS, Material.PITCHER_CROP, Material.NETHER_WART, Material.COCOA);

    private final Progress progress;

    public GoalListener(Progress progress) {
        this.progress = progress;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (event instanceof MachineBreakEvent || !CROPS.contains(block.getType())
                || !(block.getBlockData() instanceof Ageable crop) || crop.getAge() < crop.getMaximumAge()) {
            return;
        }
        harvested(event.getPlayer(), block);
    }

    /** Las bayas, que se recogen sin romper la planta. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent event) {
        harvested(event.getPlayer(), event.getHarvestedBlock());
    }

    private void harvested(Player player, Block block) {
        progress.add(player, "HARVEST_CROP", Map.of("crop", block.getType().name()), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCook(InventoryClickEvent event) {
        int amount = Crafted.cooked(event);
        if (amount > 0 && event.getWhoClicked() instanceof Player player) {
            ItemMatcher.ref(event.getCurrentItem()).ifPresent(item ->
                    progress.add(player, "COOK_ITEM", Map.of("item", item.toString()), amount));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        int amount = Crafted.amount(event);
        if (amount > 0 && event.getWhoClicked() instanceof Player player) {
            ItemMatcher.ref(event.getInventory().getResult()).ifPresent(item ->
                    progress.add(player, "CRAFT_ITEM", Map.of("item", item.toString()), amount));
        }
    }
}
