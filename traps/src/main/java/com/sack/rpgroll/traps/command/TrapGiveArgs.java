package com.sack.rpgroll.traps.command;

import java.util.OptionalInt;

/** Argumentos de {@code /trapadmin give}. */
final class TrapGiveArgs {

    private TrapGiveArgs() {
    }

    /** Ausente = 1; solo 1-64. Lo demás, vacío. */
    static OptionalInt parseAmount(String raw) {
        if (raw == null) {
            return OptionalInt.of(1);
        }

        try {
            int n = Integer.parseInt(raw.trim());
            return n >= 1 && n <= 64 ? OptionalInt.of(n) : OptionalInt.empty();
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }
}
