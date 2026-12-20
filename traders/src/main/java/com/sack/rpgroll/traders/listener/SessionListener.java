package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.traders.gui.ConfirmMenu;
import com.sack.rpgroll.traders.gui.TradersServices;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** Buzón y contratos al entrar; reservas sueltas al salir o al cerrar la confirmación. */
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
            if (player.isConnected()) {
                s.contracts().joined(player.getUniqueId());
                s.collectMail(player, () -> { });
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        s.stock().release(event.getPlayer().getUniqueId());
        s.contracts().left(event.getPlayer().getUniqueId());
        ConfirmMenu.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (ConfirmMenu.closed(event.getPlayer().getUniqueId(), event.getInventory())) {
            s.stock().release(event.getPlayer().getUniqueId());
        }
    }
}
