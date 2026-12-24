package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class ExperienceTest {
    private int total;
    private final Player player = mock(Player.class);
    private final FluidTanks tanks = new FluidTanks(List.of(new TankSpec(FluidRole.INPUT, 64_000)), (t, f) -> true);

    ExperienceTest() {
        when(player.calculateTotalExperiencePoints()).thenAnswer(i -> total);
        when(player.getLevel()).thenAnswer(i -> level(total));
        doAnswer(i -> total = i.getArgument(0)).when(player).setExperienceLevelAndProgress(anyInt());
    }

    private static int level(int points) {
        int l = 0;
        while (Experience.pointsAt(l + 1) <= points) l++;
        return l;
    }

    /** Lo que cuesta cada nivel según el juego. */
    @Test void pointsMatchTheGame() {
        int sum = 0;
        for (int l = 0; l <= 100; l++) {
            assertEquals(sum, Experience.pointsAt(l), "nivel " + l);
            sum += l < 15 ? 2 * l + 7 : l < 30 ? 5 * l - 38 : 9 * l - 158;
        }
        assertEquals(1395, Experience.pointsAt(30));
    }

    @Test void oneClickLeavesTheBarOrOneLevel() {
        assertEquals(5, Experience.deposit(165, 10, 1_000_000, false));
        assertEquals(160 - Experience.pointsAt(9), Experience.deposit(160, 10, 1_000_000, false));
        assertEquals(0, Experience.deposit(0, 0, 1_000_000, false));
        assertEquals(0, Experience.deposit(0, 0, 1_000_000, true));
        assertEquals(165, Experience.deposit(165, 10, 1_000_000, true));
        assertEquals(3, Experience.deposit(165, 10, 79, true)); // caben 3 puntos enteros, no 3,95
    }

    @Test void oneClickTakesUpToTheNextLevel() {
        assertEquals(7, Experience.withdraw(0, 0, 1_000_000, false));
        assertEquals(4, Experience.withdraw(3, 0, 1_000_000, false));
        assertEquals(2, Experience.withdraw(0, 0, 59, true)); // el resto se queda dentro
        assertEquals(0, Experience.withdraw(0, 0, 19, true));
        assertEquals(0, Experience.withdraw(Integer.MAX_VALUE, 100, 1_000_000, true));
    }

    @Test void everythingInAndOutLeavesTheSamePoints() {
        for (int l = 0; l <= 40; l++) {
            total = Experience.pointsAt(l) + l % 3;
            int before = total;
            assertEquals(before > 0, Experience.click(player, tanks, 0, true, true));
            assertEquals(0, total);
            assertEquals(before * 20L, tanks.amount(0));
            Experience.click(player, tanks, 0, false, true);
            assertEquals(before, total, "nivel " + l);
            assertEquals(0, tanks.amount(0));
        }
    }

    @Test void whatDoesNotFitStaysWithThePlayer() {
        tanks.fill(Experience.FLUID, 63_930, false); // quedan 70 mB: 3 puntos
        total = 1395;
        assertTrue(Experience.click(player, tanks, 0, true, true));
        assertEquals(1392, total);
        assertEquals(63_990, tanks.amount(0));
        assertFalse(Experience.click(player, tanks, 0, true, true));
        assertEquals(1392, total);
    }

    @Test void neverMixesWithAnotherFluid() {
        tanks.fill("water", 1_000, false);
        total = 100;
        assertFalse(Experience.click(player, tanks, 0, true, true));
        assertFalse(Experience.click(player, tanks, 0, false, true));
        assertEquals(100, total);
        assertEquals(1_000, tanks.amount(0));
    }
}
