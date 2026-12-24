package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class HiddenTargetTest {

    private final Player player = mock(Player.class);

    private boolean hidden(Class<? extends LivingEntity> type, boolean seen, boolean model) {
        LivingEntity target = mock(type);
        when(player.canSee(target)).thenReturn(seen);
        return CombatEngine.hidden(player, target, entity -> model);
    }

    @Test
    void aMobBehindAModelCanBeHit() {
        assertFalse(hidden(Husk.class, false, true));
    }

    @Test
    void aMobHiddenFromThisPlayerCannot() {
        assertTrue(hidden(Husk.class, false, false));
    }

    @Test
    void aVanishedPlayerNeverCan() {
        assertTrue(hidden(Player.class, false, false));
        assertTrue(hidden(Player.class, false, true));
    }

    @Test
    void whoIsSeenIsNotHidden() {
        assertFalse(hidden(Husk.class, true, false));
        assertFalse(hidden(Player.class, true, false));
    }
}
