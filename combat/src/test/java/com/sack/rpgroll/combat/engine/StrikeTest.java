package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import com.sack.rpgroll.combat.damage.DamageRules;
import com.sack.rpgroll.combat.damage.HitInput;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class StrikeTest {

    private static Strike strike(double knockback, double launch) {
        return new Strike(mock(Player.class), mock(LivingEntity.class),
                new HitInput(1.5, 1, 1, 1, false, false, 0, false),
                new DamageRules(true, 1, 1, 0, 0, 1, 1, 0), knockback, launch);
    }

    /** Un encantamiento que daña al mismo objetivo dentro del golpe no se multiplica otra vez. */
    @Test
    void theDamageIsScaledOnlyOnce() {
        Strike strike = strike(1, 0);
        assertEquals(15, strike.damage(10, false), 1e-9);
        assertEquals(10, strike.damage(10, false), 1e-9);
    }

    @Test
    void negativeKnockbackPullsWithoutPushingDown() {
        assertEquals(new Vector(-0.8, 0.72, 0.4), strike(-2, 0).push(new Vector(0.4, 0.36, -0.2)));
    }

    @Test
    void launchIsAddedOnceEvenWithoutKnockback() {
        Strike strike = strike(0, 0.4);
        assertEquals(new Vector(0, 0.4, 0), strike.push(new Vector(0.4, 0.36, 0)));
        assertEquals(new Vector(0, 0, 0), strike.push(new Vector(0.4, 0.36, 0)));
    }
}
