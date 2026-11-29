package com.sack.rpgroll.guilds.guild.territory;

import com.sack.rpgroll.common.block.BlockPermissionEvent;
import com.sack.rpgroll.guilds.GuildsAPI;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.GuildManager;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.Optional;

/**
 * Protección básica de territorios reclamados — spec: territorio propio
 * (sin WorldGuard). Bloquea romper/colocar bloques de no-miembros si
 * {@code protectBlocks} está activo, y PvP de no-miembros salvo que
 * {@code allowOutsiderPvp} esté habilitado.
 */
public class GuildTerritoryProtectionListener implements Listener {

    private final GuildManager guildManager;

    public GuildTerritoryProtectionListener(GuildManager guildManager) {
        this.guildManager = guildManager;
    }

    private Optional<GuildTerritory> territoryAt(org.bukkit.Location location) {
        for (Guild guild : guildManager.getAll()) {
            for (GuildTerritory territory : guild.territories()) {
                if (territory.contains(location)) {
                    return Optional.of(territory);
                }
            }
        }
        return Optional.empty();
    }

    private Optional<Guild> ownerOf(GuildTerritory territory) {
        return guildManager.getAll().stream()
                .filter(guild -> guild.territories().stream().anyMatch(t -> t == territory))
                .findFirst();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPermission(BlockPermissionEvent event) {
        if (deniesBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (deniesBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            GuildsAPI.getLangManager().send(event.getPlayer(), "guild.territory.protected");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (deniesBuild(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
            GuildsAPI.getLangManager().send(event.getPlayer(), "guild.territory.protected");
        }
    }

    private boolean deniesBuild(Player player, Location location) {
        return territoryAt(location).filter(GuildTerritory::protectBlocks)
                .map(territory -> !isMemberOfOwner(territory, player)).orElse(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Player attacker)) {
            return;
        }

        territoryAt(victim.getLocation()).ifPresent(territory -> {
            if (!territory.allowOutsiderPvp() && !isMemberOfOwner(territory, attacker)) {
                event.setCancelled(true);
                GuildsAPI.getLangManager().send(attacker, "guild.territory.no_pvp");
            }
        });
    }

    private boolean isMemberOfOwner(GuildTerritory territory, Player player) {
        return ownerOf(territory)
                .map(guild -> guild.isMember(player.getUniqueId()))
                .orElse(false);
    }

}
