package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.traders.gui.ConfirmMenu;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** Buzón al entrar; reservas sueltas al salir o al cerrar la confirmación. */
public final class SessionListener implements Listener {

    private final Plugin plugin;
    private final TradersServices s;

    public SessionListener(Plugin plugin, TradersServices s) {
        this.plugin = plugin;
        this.s = s;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Un segundo después: otros plugins (inventarios por mundo) aún están cargando el inventario al entrar.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            int before = s.mailbox().pending(player.getUniqueId()).size();
            if (before == 0) {
                return;
            }
            int left = s.mailbox().deliver(player.getUniqueId(), new PlayerTradeInventory(player, s.matcher()));
            if (left < before) {
                s.lang().send(player, "mailbox.collected");
            }
            if (left > 0) {
                s.lang().send(player, "mailbox.waiting", "count", left);
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        s.stock().release(event.getPlayer().getUniqueId());
        ConfirmMenu.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (ConfirmMenu.closed(event.getPlayer().getUniqueId(), event.getInventory())) {
            s.stock().release(event.getPlayer().getUniqueId());
        }
    }
}
