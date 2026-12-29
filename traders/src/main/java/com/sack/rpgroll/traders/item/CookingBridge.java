package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.cooking.api.CookingAPI;

import java.util.List;

/**
 * {@code rpgcooking:<id>}: un plato vale con cualquier calidad, pero no pasado ni empezado. Solo para reconocerlos: crearlos ya
 * lo ofrece Cooking.
 */
public final class CookingBridge {

    private CookingBridge() {
    }

    public static ExternalItems open() {
        return new ExternalItems("rpgcooking", List::of, id -> null, item -> CookingAPI.id(item).orElse(null));
    }
}
