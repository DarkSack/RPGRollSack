package com.sack.rpgroll.combat.mastery;

/**
 * Cuánta experiencia pide cada nivel: {@code base} para pasar del 1 al 2 y cada nivel {@code growth} veces más que el
 * anterior, hasta {@code maxLevel}.
 */
public record MasteryCurve(int maxLevel, double base, double growth) {

    public MasteryCurve {
        if (maxLevel < 1 || base <= 0 || growth < 1) {
            throw new IllegalArgumentException("max-level va desde 1, base tiene que ser mayor que 0 y growth, 1 o más");
        }
    }

    /** Lo que falta para pasar de {@code level} al siguiente; 0 en el máximo. */
    public double toNext(int level) {
        return level >= maxLevel ? 0 : base * Math.pow(growth, level - 1);
    }

    /** Experiencia total para llegar a {@code level}. */
    public double total(int level) {
        double sum = 0;
        for (int l = 1; l < Math.min(level, maxLevel); l++) {
            sum += toNext(l);
        }
        return sum;
    }

    public int level(double xp) {
        int level = 1;
        double need = toNext(1);
        while (level < maxLevel && xp >= need - 1e-9) {
            xp -= need;
            level++;
            need = toNext(level);
        }
        return level;
    }
}
