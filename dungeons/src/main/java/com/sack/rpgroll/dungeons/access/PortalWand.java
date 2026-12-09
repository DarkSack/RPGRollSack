package com.sack.rpgroll.dungeons.access;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Vara de blaze para marcar las dos esquinas de un portal: clic izquierdo la primera, derecho la segunda. */
public final class PortalWand implements Listener {

    public static final NamespacedKey KEY = new NamespacedKey("rpgroll-dungeons", "wand");

    private record Corners(String world, int[] first, int[] second) {
    }

    private final LangManager lang;
    private final Map<UUID, Corners> corners = new HashMap<>();

    public PortalWand(LangManager lang) {
        this.lang = lang;
    }

    public void give(Player player) {
        ItemStack wand = new ItemBuilder(Material.BLAZE_ROD)
                .setName(ComponentUtils.parse(lang.raw("access.wand.name")))
                .setLore(ComponentUtils.parse(lang.raw("access.wand.lore")))
                .build();
        wand.editMeta(meta -> meta.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE, (byte) 1));
        player.getInventory().addItem(wand);
    }

    /** Las dos esquinas, en el mundo donde está el jugador; vacío si falta alguna o las marcó en otro mundo. */
    public Optional<int[][]> selection(Player player) {
        Corners c = corners.get(player.getUniqueId());
        if (c == null || c.first() == null || c.second() == null
                || !c.world().equals(player.getWorld().getName())) {
            return Optional.empty();
        }
        return Optional.of(new int[][] { c.first(), c.second() });
    }

    private static boolean isWand(ItemStack item) {
        return item != null && item.getType() == Material.BLAZE_ROD && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(KEY, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        if (event.getHand() != EquipmentSlot.HAND || !isWand(event.getItem())) {
            return;
        }
        boolean first = event.getAction() == Action.LEFT_CLICK_BLOCK;
        if (!first && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("rpgrolldungeons.admin.*")) {
            return;
        }
        event.setCancelled(true);
        Block block = event.getClickedBlock();
        int[] point = { block.getX(), block.getY(), block.getZ() };
        String world = block.getWorld().getName();

        Corners old = corners.get(player.getUniqueId());
        if (old == null || !old.world().equals(world)) {
            old = new Corners(world, null, null);
        }
        corners.put(player.getUniqueId(), first ? new Corners(world, point, old.second())
                : new Corners(world, old.first(), point));
        lang.send(player, first ? "access.wand.first" : "access.wand.second", "x", point[0], "y", point[1], "z",
                point[2]);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        corners.remove(event.getPlayer().getUniqueId());
    }
}
