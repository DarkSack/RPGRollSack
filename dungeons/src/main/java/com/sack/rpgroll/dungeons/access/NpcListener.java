package com.sack.rpgroll.dungeons.access;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.function.BiConsumer;

/** Clic derecho en un NPC de mazmorra: abre su menú de entrada. */
public final class NpcListener implements Listener {

    private final BiConsumer<Player, String> open;

    public NpcListener(BiConsumer<Player, String> open) {
        this.open = open;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        String dungeonId = DungeonNpcs.dungeonOf(event.getRightClicked());
        if (dungeonId != null) {
            event.setCancelled(true);
            open.accept(event.getPlayer(), dungeonId);
        }
    }
}
