package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;

/** Qué hace cada cara de una máquina o de un dispositivo con depósitos, en el orden de {@code BlockPos.neighbours()}: N, S, E, W, UP, DOWN. */
public final class Faces {
    public enum Mode { IN, OUT, OFF }

    private static final String KEY = "faces";
    private static final String LETTERS = "IOX"; // en el orden de Mode
    private static final String DEFAULT = "IIIIII";

    private Faces() {}

    /** Si sus caras cuentan; las de los demás admiten siempre y no sacan nada. */
    public static boolean has(DeviceType t) {
        return t instanceof MachineType || !t.tanks().isEmpty();
    }

    public static Mode mode(DeviceView d, int face) {
        return Mode.values()[LETTERS.indexOf(read(d).charAt(face))];
    }

    /** IN, OUT, OFF y otra vez IN. */
    public static void cycle(DeviceView d, int face) {
        StringBuilder s = new StringBuilder(read(d));
        s.setCharAt(face, LETTERS.charAt((mode(d, face).ordinal() + 1) % LETTERS.length()));
        d.data(KEY, s.toString());
    }

    /** La cara por la que el vecino de {@code face} toca a esta máquina. */
    public static int opposite(int face) {
        return face ^ 1; // van por parejas
    }

    private static String read(DeviceView d) {
        String s = d.data(KEY);
        return s != null && s.length() == 6 && s.chars().allMatch(c -> LETTERS.indexOf(c) >= 0) ? s : DEFAULT;
    }
}
