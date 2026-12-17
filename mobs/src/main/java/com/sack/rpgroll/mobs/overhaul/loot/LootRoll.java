package com.sack.rpgroll.mobs.overhaul.loot;

import com.sack.rpgroll.mobs.core.MobLootEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntBinaryOperator;

/** Tirada de una tabla: cada entrada pasa por su probabilidad (0-100) y recibe una cantidad en su rango. */
public final class LootRoll {

    public record Rolled(MobLootEntry entry, int amount) {
    }

    private LootRoll() {
    }

    /**
     * @param rng     número en [0,1)
     * @param between cantidad entre mínimo y máximo, ambos incluidos
     */
    public static List<Rolled> roll(LootTable table, DoubleSupplier rng, IntBinaryOperator between) {

        List<Rolled> result = new ArrayList<>();

        for (MobLootEntry entry : table.entries()) {
            if (rng.getAsDouble() * 100 < entry.chance()) {
                result.add(new Rolled(entry, between.applyAsInt(entry.amountMin(), entry.amountMax())));
            }
        }

        return result;
    }

}
