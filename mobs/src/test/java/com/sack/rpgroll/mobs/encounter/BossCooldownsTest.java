package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.overhaul.FakeMob;

import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class BossCooldownsTest {

    private static final EncounterDefinition GUARDIAN = EncounterParserTest.parse(EncounterParserTest.MINIMAL);
    private static final EncounterDefinition OTHER = EncounterParserTest.parse(EncounterParserTest.MINIMAL
            .replace("id: guardian", "id: Otro Jefe") + "player-cooldown: 1m\n");

    private long now = 5000;
    private final BossCooldowns cooldowns = new BossCooldowns(() -> now);
    private final Player ana = new FakeMob<>(Player.class, EntityType.PLAYER, mock(World.class), Map.of()).entity;

    @Test
    void cooldownIsPerBoss() {
        cooldowns.start(ana, GUARDIAN);
        assertEquals(1_800_000, cooldowns.left(ana, GUARDIAN));
        assertEquals(0, cooldowns.left(ana, OTHER));
        cooldowns.start(ana, OTHER);
        assertEquals(60_000, cooldowns.left(ana, OTHER));
    }

    @Test
    void aPastCooldownIsOver() {
        cooldowns.start(ana, OTHER);
        now += 59_000;
        assertEquals(1000, cooldowns.left(ana, OTHER));
        now += 2000;
        assertEquals(0, cooldowns.left(ana, OTHER));
    }

}
