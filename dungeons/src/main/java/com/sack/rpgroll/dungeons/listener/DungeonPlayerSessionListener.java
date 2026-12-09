package com.sack.rpgroll.dungeons.listener;

import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.ReturnPoint;
import com.sack.rpgroll.dungeons.instance.InstanceManager;
import com.sack.rpgroll.dungeons.player.DungeonPlayerStateManager;
import com.sack.rpgroll.guilds.team.TeamManager;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.UUID;

/**
 * Al desconectarse: sale del grupo temporal, guarda/descarga su estado
 * de cooldowns y queda ausente en la corrida (conserva su sitio unos
 * minutos). Al volver a tiempo, el motor lo devuelve a la sala.
 */
public class DungeonPlayerSessionListener implements Listener {

    private final DungeonEngine engine;
    private final TeamManager teamManager;
    private final DungeonPlayerStateManager stateManager;
    /** Nulo sin mazmorras instanciadas. */
    private final InstanceManager instances;

    public DungeonPlayerSessionListener(DungeonEngine engine, TeamManager teamManager,
            DungeonPlayerStateManager stateManager) {
        this(engine, teamManager, stateManager, null);
    }

    public DungeonPlayerSessionListener(DungeonEngine engine, TeamManager teamManager,
            DungeonPlayerStateManager stateManager, InstanceManager instances) {
        this.engine = engine;
        this.teamManager = teamManager;
        this.stateManager = stateManager;
        this.instances = instances;
    }

    /** Vuelve a tiempo a su corrida o, si el servidor se cayó con el jugador dentro, a donde estaba. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {

        Player player = event.getPlayer();
        engine.onRejoin(player);

        // Su corrida estaba suspendida: se retoma; mientras se pega, espera en su punto de vuelta.
        if (instances != null && engine.findSessionByPlayer(player.getUniqueId()).isEmpty()
                && instances.tryResume(player)) {
            return;
        }
        Location back = pendingReturn(player);

        // Si entra muerto, el punto espera a que reaparezca.
        if (back != null && !player.isDead() && player.teleport(back)) {
            ReturnPoint.clear(player);
        }
    }

    /** La corrida acabó mientras estaba en la pantalla de muerte. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {

        Location back = pendingReturn(event.getPlayer());

        if (back != null) {
            event.setRespawnLocation(back);
            ReturnPoint.clear(event.getPlayer());
        }
    }

    private Location pendingReturn(Player player) {
        return engine.findSessionByPlayer(player.getUniqueId()).isPresent() ? null : ReturnPoint.pending(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {

        UUID playerId = event.getPlayer().getUniqueId();

        teamManager.onQuit(playerId);
        stateManager.unload(playerId);

        engine.onQuit(event.getPlayer());
    }

}
