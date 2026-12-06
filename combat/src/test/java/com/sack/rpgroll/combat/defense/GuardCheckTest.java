package com.sack.rpgroll.combat.defense;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.defense.GuardCheck.Hit;
import com.sack.rpgroll.combat.defense.GuardCheck.Outcome;
import com.sack.rpgroll.combat.defense.GuardCheck.Result;
import com.sack.rpgroll.combat.model.Guard;
import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

class GuardCheckTest {

    private static final double EPS = 1e-9;
    /** Para la mitad, cubre 140°, cuesta lo normal, parry en los 5 primeros ticks. */
    private static final Guard KATANA = new Guard(0.5, 140, 1, 5, 2, 1);
    /** stamina-per-damage 1,5, con parry. */
    private static final CombatSettings.Defense RULES = defaults();

    private static CombatSettings.Defense defaults() {
        MemoryConfiguration none = new MemoryConfiguration();
        return CombatSettings.from(none, none, none, none, none).defense();
    }

    /** Un arma, golpe de 10 de frente, guardia desde hace 20 ticks, mucha stamina. */
    private static Hit weapon() {
        return new Hit(false, 0, 0, 10, 20, true, false, 1, 100);
    }

    @Test
    void weaponBlocksItsShareAndChargesStamina() {
        Result r = GuardCheck.resolve(KATANA, RULES, weapon());
        assertEquals(Outcome.BLOCK, r.outcome());
        assertEquals(5, r.blocked(), EPS);
        assertEquals(7.5, r.cost(), EPS);
    }

    @Test
    void weaponCoversOnlyItsAngle() {
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(KATANA, RULES, weapon().withDegrees(70)).outcome());
        assertEquals(Outcome.NONE, GuardCheck.resolve(KATANA, RULES, weapon().withDegrees(71)).outcome());
    }

    @Test
    void weaponGuardIsNotUpUntilItRises() {
        assertEquals(Outcome.NONE, GuardCheck.resolve(KATANA, RULES, weapon().withActive(-1)).outcome());
    }

    @Test
    void shieldOnlyCountsWhatVanillaBlocked() {
        Hit blocked = new Hit(true, 10, 120, 10, 20, true, false, 1, 100);
        Result r = GuardCheck.resolve(KATANA, RULES, blocked);
        assertEquals(Outcome.BLOCK, r.outcome());
        assertEquals(10, r.blocked(), EPS, "el escudo para lo suyo, no la reducción de la familia");
        assertEquals(15, r.cost(), EPS);
        assertEquals(Outcome.NONE, GuardCheck.resolve(KATANA, RULES,
                new Hit(true, 0, 0, 10, 20, true, false, 1, 100)).outcome(), "vanilla no lo paró: por la espalda");
    }

    @Test
    void earlyHitIsAParryAndCostsNothing() {
        Result r = GuardCheck.resolve(KATANA, RULES, weapon().withActive(5));
        assertEquals(Outcome.PARRY, r.outcome());
        assertEquals(10, r.blocked(), EPS);
        assertEquals(0, r.cost(), EPS);
        assertEquals(Outcome.PARRY, GuardCheck.resolve(KATANA, RULES, weapon().withActive(0)).outcome());
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(KATANA, RULES, weapon().withActive(6)).outcome());
    }

    @Test
    void noParryWhenRaisedTooSoonDisabledOrWithoutWindow() {
        Hit early = weapon().withActive(1);
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(KATANA, RULES,
                new Hit(false, 0, 0, 10, 1, false, false, 1, 100)).outcome(), "recién subida y bajada");
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(new Guard(0.5, 140, 1, 0, 2, 1), RULES, early).outcome());
        MemoryConfiguration off = new MemoryConfiguration();
        off.set("parry.enabled", false);
        MemoryConfiguration none = new MemoryConfiguration();
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(KATANA,
                CombatSettings.from(none, none, none, none, off).defense(), early).outcome());
    }

    @Test
    void heavyAttacksCostMoreAndBreakTheGuard() {
        Result heavy = GuardCheck.resolve(KATANA, RULES, weapon().withGuardDamage(2));
        assertEquals(15, heavy.cost(), EPS);
        Result broken = GuardCheck.resolve(KATANA, RULES, weapon().withGuardDamage(2).withStamina(14));
        assertEquals(Outcome.BREAK, broken.outcome());
        assertEquals(5, broken.blocked(), EPS, "el golpe que rompe la guardia se para igual");
    }

    @Test
    void familyStaminaScalesTheCost() {
        Guard steady = new Guard(0.5, 140, 0.4, 5, 2, 1);
        assertEquals(3, GuardCheck.resolve(steady, RULES, weapon()).cost(), EPS);
    }

    @Test
    void projectilesFollowTheSetting() {
        Hit arrow = new Hit(false, 0, 0, 10, 20, true, true, 1, 100);
        assertEquals(Outcome.BLOCK, GuardCheck.resolve(KATANA, RULES, arrow).outcome());
        MemoryConfiguration off = new MemoryConfiguration();
        off.set("guard.projectiles", false);
        MemoryConfiguration none = new MemoryConfiguration();
        assertEquals(Outcome.NONE, GuardCheck.resolve(KATANA,
                CombatSettings.from(none, none, none, none, off).defense(), arrow).outcome());
    }
}
