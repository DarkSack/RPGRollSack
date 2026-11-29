package com.sack.rpgroll.common.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoublePredicate;

/** Importes rechazados, conservados por separado para que un premio grande no bloquee los pequeños. */
public final class PendingRewardMoney {

    private final List<Double> amounts = new ArrayList<>();

    public void add(double amount) {
        if (Double.isFinite(amount) && amount > 0) {
            amounts.add(amount);
        }
    }

    public List<Double> snapshot() {
        return List.copyOf(amounts);
    }

    public boolean retry(DoublePredicate deposit) {
        return amounts.removeIf(deposit::test);
    }
}
