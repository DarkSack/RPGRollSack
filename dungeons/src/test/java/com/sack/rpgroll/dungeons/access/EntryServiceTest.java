package com.sack.rpgroll.dungeons.access;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.guilds.team.Team;
import com.sack.rpgroll.guilds.team.TeamManager;
import com.sack.rpgroll.guilds.team.TeamRole;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EntryServiceTest {

    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final DungeonManager dungeons = mock(DungeonManager.class);
    private final TeamManager teams = mock(TeamManager.class);
    private final DungeonEngine engine = mock(DungeonEngine.class);
    private final LangManager lang = mock(LangManager.class);
    private final DungeonDefinition crypt = mock(DungeonDefinition.class);
    private final EntryService service = new EntryService(dungeons, teams, engine, lang);

    EntryServiceTest() {
        DungeonDifficulty normal = mock(DungeonDifficulty.class);
        when(normal.id()).thenReturn("normal");
        when(crypt.id()).thenReturn("crypt");
        when(crypt.difficulties()).thenReturn(List.of(normal));
        when(dungeons.get("crypt")).thenReturn(Optional.of(crypt));
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    private Player online(String name) {
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn(name);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        return player;
    }

    @Test
    void entryServiceRoutesInstanced() {
        Player leader = online("Ana");
        Player member = online("Beto");
        Team team = new Team(leader.getUniqueId());
        team.addMember(member.getUniqueId(), TeamRole.MEMBER);
        when(teams.getTeam(leader.getUniqueId())).thenReturn(Optional.of(team));
        when(engine.tryEnter(team, crypt, "normal")).thenReturn(DungeonEngine.EnterResult.OK_BUILDING);

        assertEquals(DungeonEngine.EnterResult.OK_BUILDING, service.enter(leader, "crypt", null));

        verify(lang).send(leader, "command.dungeon.enter.building");
        verify(lang).send(member, "command.dungeon.enter.building");
    }

    @Test
    void soloPlayerEntersAlone() {
        Player solo = online("Ana");
        when(teams.getTeam(solo.getUniqueId())).thenReturn(Optional.empty());
        when(engine.tryEnter(any(Team.class), eq(crypt), eq("normal")))
                .thenReturn(DungeonEngine.EnterResult.ON_COOLDOWN);

        assertEquals(DungeonEngine.EnterResult.ON_COOLDOWN, service.enter(solo, "crypt", "normal"));
        verify(lang).send(solo, "command.dungeon.enter.on_cooldown");
    }

    @Test
    void nonLeaderSeesWaitMessage() {
        Player leader = online("Ana");
        Player member = online("Beto");
        Team team = new Team(leader.getUniqueId());
        team.addMember(member.getUniqueId(), TeamRole.MEMBER);
        when(teams.getTeam(member.getUniqueId())).thenReturn(Optional.of(team));
        when(teams.getTeam(leader.getUniqueId())).thenReturn(Optional.of(team));

        assertFalse(service.mayChoose(member));
        assertTrue(service.mayChoose(leader));

        verify(lang).send(member, "access.wait_leader", "leader", "Ana");
        verify(lang, never()).send(eq(leader), anyString(), any(Object[].class));
        assertEquals(null, service.enter(member, "crypt", null));
        verify(engine, never()).tryEnter(any(), any(), anyString());
    }

    @Test
    void unknownDungeon() {
        Player solo = online("Ana");
        when(dungeons.get("nope")).thenReturn(Optional.empty());

        assertEquals(null, service.enter(solo, "nope", null));
        verify(lang).send(solo, "command.dungeon.not_found", "id", "nope");
    }
}
