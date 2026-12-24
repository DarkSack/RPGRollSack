package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.effects.api.EffectsAPI;
import org.bukkit.entity.Player;

/** RPGRoll-Effects. Antes de tocar esta clase hay que saber que está: importa las suyas. */
public final class EffectsBridge {

    private EffectsBridge() {
    }

    public static void apply(Player player, String effect) {
        if (EffectsAPI.isReady()) {
            EffectsAPI.get().apply(effect, player);
        }
    }
}
