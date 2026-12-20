package com.sack.rpgroll.traders.contract;

import com.sack.rpgroll.traders.model.ItemRef;

import java.util.Map;

/**
 * @param objective tipo de objetivo de RPGRoll-Quests; null = es una entrega
 * @param params    los del objetivo, escritos como los manda quien lo avanza
 * @param item      lo que se entrega; null si no es una entrega
 */
public record Goal(String objective, Map<String, String> params, ItemRef item, int amount) {
}
