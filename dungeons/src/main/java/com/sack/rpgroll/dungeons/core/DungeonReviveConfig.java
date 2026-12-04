package com.sack.rpgroll.dungeons.core;

import org.bukkit.Material;

public record DungeonReviveConfig(ReviveMode mode, long reviveTimerMillis, String itemMaterial) {

    public DungeonReviveConfig {
        mode = mode == null ? ReviveMode.NONE : mode;
    }

    /** El ítem que gasta WITH_ITEM, o null si no hay o no existe. */
    public Material material() {
        return itemMaterial == null || itemMaterial.isBlank() ? null : Material.matchMaterial(itemMaterial);
    }

    public static DungeonReviveConfig none() {
        return new DungeonReviveConfig(ReviveMode.NONE, 0, null);
    }

}
