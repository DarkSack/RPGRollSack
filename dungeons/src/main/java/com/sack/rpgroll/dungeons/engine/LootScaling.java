package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.LootType;

/**
 * Cómo aplica {@code loot-multiplier}: más cantidad de lo que se cuenta (dinero, experiencia, materiales) y más
 * probabilidad de lo que sale de uno en uno. Así una dificultad alta no entrega dos veces la misma espada.
 * Comandos y misiones no cambian.
 */
final class LootScaling {

    private LootScaling() {
    }

    static double chance(DungeonLootEntry entry, double multiplier) {
        return single(entry) ? Math.min(100, entry.chance() * multiplier) : entry.chance();
    }

    static int amount(DungeonLootEntry entry, int rolled, double multiplier) {
        boolean counted = entry.type() == LootType.MONEY || entry.type() == LootType.EXPERIENCE
                || entry.type() == LootType.ITEM && !single(entry);
        return counted ? (int) Math.max(1, Math.round(rolled * multiplier)) : rolled;
    }

    private static boolean single(DungeonLootEntry entry) {
        return entry.type() == LootType.ITEM && entry.amountMax() == 1;
    }
}
