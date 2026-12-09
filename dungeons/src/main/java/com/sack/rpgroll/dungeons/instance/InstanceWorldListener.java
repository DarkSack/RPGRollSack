package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.ReturnPoint;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * El mundo de instancias es solo para jugar: quien llega sin corrida (un {@code /tp}, una cama, un portal) vuelve a su
 * punto de vuelta o al spawn del mundo principal, salvo los administradores. Morir ahí no suelta nada si
 * {@code keep-inventory} está activo, y no aparecen criaturas por su cuenta.
 */
public final class InstanceWorldListener implements Listener {

    static final String ADMIN = "rpgrolldungeons.admin.*";

    private final InstancesConfig config;
    private final DungeonEngine engine;

    public InstanceWorldListener(InstancesConfig config, DungeonEngine engine) {
        this.config = config;
        this.engine = engine;
    }

    private boolean isInstances(World world) {
        return world != null && config.world().equals(world.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        sendAwayIfStranger(event.getPlayer());
    }

    /** Después del oyente de sesiones: para entonces ya volvió a su corrida o empezó a retomarla. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        sendAwayIfStranger(event.getPlayer());
    }

    private void sendAwayIfStranger(Player player) {

        if (!isInstances(player.getWorld()) || player.hasPermission(ADMIN)
                || engine.findSessionByPlayer(player.getUniqueId()).isPresent()) {
            return;
        }
        Location back = ReturnPoint.pending(player);
        if (back == null || isInstances(back.getWorld())) {
            back = Bukkit.getWorlds().get(0).getSpawnLocation();
        }
        player.teleport(back);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {

        if (!config.keepInventory() || !isInstances(event.getEntity().getWorld())) {
            return;
        }
        event.setKeepInventory(true);
        event.getDrops().clear();
        event.setKeepLevel(true);
        event.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL
                && isInstances(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }
}
