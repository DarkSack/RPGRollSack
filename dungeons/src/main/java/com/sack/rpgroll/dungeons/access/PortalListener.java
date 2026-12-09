package com.sack.rpgroll.dungeons.access;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Abre el menú una vez por entrada: moverse dentro del portal no lo reabre; salir y volver a entrar sí. */
public final class PortalListener implements Listener {

    private final PortalStore portals;
    private final BiConsumer<Player, Portal> open;
    /** En qué portal está cada jugador ahora mismo. */
    private final Map<UUID, String> inside = new HashMap<>();

    public PortalListener(PortalStore portals, BiConsumer<Player, Portal> open) {
        this.portals = portals;
        this.open = open;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || sameBlock(from, to)) {
            return;
        }
        Player player = event.getPlayer();
        Portal portal = portals.at(to).orElse(null);
        if (portal == null) {
            inside.remove(player.getUniqueId());
            return;
        }
        if (!portal.id().equals(inside.put(player.getUniqueId(), portal.id()))) {
            open.accept(player, portal);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        inside.remove(event.getPlayer().getUniqueId());
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}
