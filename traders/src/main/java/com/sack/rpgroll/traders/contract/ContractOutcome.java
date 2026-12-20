package com.sack.rpgroll.traders.contract;

import java.util.Locale;

/** Qué pasó al aceptar, entregar, abandonar o volver a sortear. */
public enum ContractOutcome {
    SUCCESS, NOT_OFFERED, LOCKED, TOO_MANY, ALREADY, COOLDOWN, ALREADY_THERE, UNAVAILABLE, WRONG_BOARD, MISSING_ITEMS,
    NO_SPACE, NO_REROLLS, INSUFFICIENT_FUNDS, STORAGE_UNAVAILABLE;

    public String langKey() {
        return "contract.outcome." + name().toLowerCase(Locale.ROOT);
    }
}
