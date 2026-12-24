package com.sack.rpgroll.utilities.fluid;

import org.bukkit.entity.Player;

/** La experiencia de los jugadores como fluido, contada en puntos exactos: un nivel no vale lo mismo que otro. */
public final class Experience {
    public static final String FLUID = "experience";
    public static final long MB_PER_POINT = 20;

    private Experience() {
    }

    /** Los puntos con los que empieza ese nivel, como en el juego. */
    public static int pointsAt(int level) {
        long l = Math.max(0, level);
        double points = l <= 16 ? l * l + 6 * l : l <= 31 ? 2.5 * l * l - 40.5 * l + 360 : 4.5 * l * l - 162.5 * l + 2220;
        return (int) Math.min(Integer.MAX_VALUE, Math.round(points));
    }

    /**
     * Los puntos que deja un jugador: lo que lleva de barra o, sin nada de barra, su último nivel; con {@code all}, todos.
     * Nunca más de los que caben enteros en {@code freeMb}.
     */
    static int deposit(int total, int level, long freeMb, boolean all) {
        int start = pointsAt(level);
        int wanted = all ? total : total > start ? total - start : total - pointsAt(level - 1);
        return (int) Math.max(0, Math.min(wanted, freeMb / MB_PER_POINT));
    }

    /** Los puntos que se lleva: los que faltan para el nivel siguiente o, con {@code all}, todos los enteros que haya. */
    static int withdraw(int total, int level, long storedMb, boolean all) {
        long wanted = all ? Integer.MAX_VALUE - (long) total : pointsAt(level + 1) - (long) total;
        return (int) Math.max(0, Math.min(wanted, storedMb / MB_PER_POINT));
    }

    /** Pasa puntos entre el jugador y ese depósito, que tiene experiencia o la admite. Dice si pasó alguno. */
    public static boolean click(Player p, FluidTanks tanks, int tank, boolean in, boolean all) {
        int total = p.calculateTotalExperiencePoints();
        if (in) {
            int n = deposit(total, p.getLevel(), tanks.fillTank(tank, FLUID, Long.MAX_VALUE, true), all);
            if (n == 0) return false;
            p.setExperienceLevelAndProgress(total - n); // primero se quita de donde estaba
            tanks.fillTank(tank, FLUID, n * MB_PER_POINT, false);
            return true;
        }
        int n = FLUID.equals(tanks.fluid(tank)) ? withdraw(total, p.getLevel(), tanks.amount(tank), all) : 0;
        if (n == 0) return false;
        tanks.drain(tank, n * MB_PER_POINT, false);
        p.setExperienceLevelAndProgress(total + n);
        return true;
    }
}
