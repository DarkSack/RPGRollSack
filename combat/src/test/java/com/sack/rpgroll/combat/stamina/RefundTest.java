package com.sack.rpgroll.combat.stamina;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;

class RefundTest {

    private static double total(Refund refund, long from, long to) {
        double sum = 0;
        for (long t = from; t <= to; t += 10) {
            sum += refund.due(10, t);
        }
        return sum;
    }

    @Test
    void givesBackWhatTheFightTookAfterTheDelayAndNotMore() {
        Refund refund = new Refund(10, 20, 0);
        refund.spent(14, 100);
        assertEquals(0, total(refund, 100, 119), 1e-9);
        assertEquals(5, refund.due(10, 120), 1e-9);
        assertEquals(9, total(refund, 130, 1000), 1e-9);
        assertTrue(refund.over(1000));
    }

    @Test
    void alsoGivesBackTheCombatDrainOnlyWhileTheFightLasts() {
        // 2 por segundo durante los 10 s de combate, más los 14 del ataque.
        Refund refund = new Refund(10, 20, 0.1);
        refund.spent(14, 0);
        assertEquals(34, total(refund, 10, 2000), 1e-9);
    }

    @Test
    void owesNothingOnceFull() {
        Refund refund = new Refund(10, 20, 0);
        refund.spent(50, 0);
        refund.forgive();
        assertEquals(0, total(refund, 20, 500), 1e-9);
        assertFalse(refund.over(150));
    }

    /** El archivo de fábrica de Extras: en combate resta 2 por segundo. */
    @Test
    void readsTheCombatDrainOfExtras() {
        YamlConfiguration stat = YamlConfiguration.loadConfiguration(
                new File("../extras/src/main/resources/stats/stamina.yml"));
        assertEquals(0.1, ExtrasStamina.combatDrain(stat), 1e-9);
        assertEquals(0, ExtrasStamina.combatDrain(new YamlConfiguration()), 1e-9);
    }
}
