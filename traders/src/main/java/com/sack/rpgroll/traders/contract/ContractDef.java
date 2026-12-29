package com.sack.rpgroll.traders.contract;

import org.bukkit.Material;

import java.time.Duration;
import java.util.Map;

/**
 * Un encargo concreto: una variante de una plantilla de {@code contracts.yml}.
 *
 * @param duration   plazo, desde que se acepta
 * @param cooldown   cuánto esperar tras cerrar uno de la misma plantilla; null = nada
 * @param levels     nivel que pide con cada comerciante o facción
 * @param permission null = ninguno
 */
public record ContractDef(String template, String variant, ContractType type, String title, String name, Material icon,
                          String rarity, Slot slot, Duration duration, Duration cooldown, Map<String, String> levels,
                          String permission, Goal goal, Reward reward) {

    /** Cómo empiezan las misiones que Traders registra en RPGRoll-Quests. */
    public static final String QUEST_PREFIX = "traders_";

    public String id() {
        return template + "_" + variant;
    }

    public String questId() {
        return QUEST_PREFIX + id();
    }

    public boolean delivery() {
        return type == ContractType.DELIVERY;
    }

    /** Si pide algo de RPGRoll-Cooking. */
    public boolean needsCooking() {
        return goal.item() != null ? goal.item().type().equals("rpgcooking")
                : goal.params().values().stream().anyMatch(v -> v.startsWith("rpgcooking:"));
    }
}
