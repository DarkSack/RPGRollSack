package com.sack.rpgroll.dungeons.access;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonEngine.EnterResult;
import com.sack.rpgroll.guilds.team.Team;
import com.sack.rpgroll.guilds.team.TeamManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Entrar a una mazmorra, igual desde {@code /dungeon enter}, un portal, un NPC o el menú. Las instanciadas pasan por
 * la puerta de instancias del motor ({@link DungeonEngine#tryEnter}).
 */
public final class EntryService {

    private final DungeonManager dungeons;
    private final TeamManager teams;
    private final DungeonEngine engine;
    private final LangManager lang;

    public EntryService(DungeonManager dungeons, TeamManager teams, DungeonEngine engine, LangManager lang) {
        this.dungeons = dungeons;
        this.teams = teams;
        this.engine = engine;
        this.lang = lang;
    }

    private Team teamOf(Player player) {
        return teams.getTeam(player.getUniqueId()).orElseGet(() -> new Team(player.getUniqueId()));
    }

    /** Portal y NPC: solo el líder elige; los demás reciben un aviso para que esperen. */
    public boolean mayChoose(Player player) {
        Team team = teamOf(player);
        if (team.isLeader(player.getUniqueId())) {
            return true;
        }
        Player leader = Bukkit.getPlayer(team.leaderId());
        lang.send(player, "access.wait_leader", "leader",
                leader != null ? leader.getName() : Bukkit.getOfflinePlayer(team.leaderId()).getName());
        return false;
    }

    /**
     * @param difficultyId nulo = la primera
     * @return nulo si ni se intentó (no existe o no es el líder); cada caso ya se avisó
     */
    public EnterResult enter(Player player, String dungeonId, String difficultyId) {

        DungeonDefinition definition = dungeons.get(dungeonId).orElse(null);
        if (definition == null) {
            lang.send(player, "command.dungeon.not_found", "id", dungeonId);
            return null;
        }
        String difficulty = difficultyId != null ? difficultyId : definition.difficulties().get(0).id();

        Team team = teamOf(player);
        if (!team.isLeader(player.getUniqueId())) {
            lang.send(player, "command.dungeon.enter.not_leader");
            return null;
        }

        EnterResult result = engine.tryEnter(team, definition, difficulty);
        switch (result) {
            case OK_STARTED -> {
            }
            case OK_BUILDING -> toMembers(team, "command.dungeon.enter.building");
            case OK_QUEUED -> toMembers(team, "command.dungeon.enter.queued");
            case ALREADY_RUNNING -> lang.send(player, "command.dungeon.enter.already_running");
            case PARTY_TOO_SMALL -> lang.send(player, "command.dungeon.enter.party_too_small",
                    "min", definition.minPlayers());
            case PARTY_TOO_LARGE -> lang.send(player, "command.dungeon.enter.party_too_large",
                    "max", definition.maxPlayers());
            case ON_COOLDOWN -> lang.send(player, "command.dungeon.enter.on_cooldown");
            case DIFFICULTY_NOT_FOUND -> lang.send(player, "command.dungeon.enter.difficulty_not_found",
                    "difficulty", difficulty);
            case NOT_READY -> lang.send(player, "command.dungeon.enter.not_ready");
        }
        return result;
    }

    private void toMembers(Team team, String key) {
        for (var memberId : team.members()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                lang.send(member, key);
            }
        }
    }
}
