package com.sack.rpgroll.utilities.machine;

/**
 * La operación en marcha, con lo que cuesta ya fijado: cambiar las mejoras o añadir material a mitad solo cuenta para la
 * siguiente. {@code perTick} es el de todas las operaciones juntas.
 */
public record MachineJob(String recipe, int operations, int duration, long perTick, int progress) {
    /** La mayor tanda de un archivo por la mejora de paralelo. */
    private static final int MAX_OPERATIONS = 64 * Upgrades.MAX_OPERATIONS;

    String encode() {
        return recipe + "|" + operations + "|" + duration + "|" + perTick + "|" + progress;
    }

    /** Null si falta o no es válida. */
    static MachineJob decode(String s) {
        String[] p = s == null ? new String[0] : s.split("\\|", -1);
        if (p.length != 5) return null;
        try {
            MachineJob j = new MachineJob(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Long.parseLong(p[3]),
                    Integer.parseInt(p[4]));
            return !j.recipe.isEmpty() && j.operations >= 1 && j.operations <= MAX_OPERATIONS && j.duration >= 1
                    && j.perTick >= 0 && j.progress >= 0 && j.progress <= j.duration ? j : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    MachineJob advance(int ticks) {
        return new MachineJob(recipe, operations, duration, perTick, progress + ticks);
    }

    boolean done() {
        return progress >= duration;
    }
}
