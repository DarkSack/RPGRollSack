package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;

/**
 * @param maxUses 0 = sin límite
 * @param price   null = sin dinero; con SELL_TO_PLAYER lo paga el jugador, con BUY_FROM_PLAYER lo cobra
 */
public record TradeDef(String id, Direction direction, List<ItemStackDef> costs, List<ItemStackDef> result,
                       int maxUses, String rarity, TradeKind kind, PriceDef price) implements RPGContent {

    public TradeDef {
        costs = List.copyOf(costs);
        result = List.copyOf(result);
    }
}
