package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Map;

/**
 * @param maxUses 0 = sin límite
 * @param price   null = sin dinero; con SELL_TO_PLAYER lo paga el jugador, con BUY_FROM_PLAYER lo cobra
 * @param stock   null = el del comerciante
 * @param special null = nunca sale de oferta
 * @param requires lo que pide; nunca null
 * @param reputation puntos que da o quita cada vez, por id de comerciante o facción
 * @param plugin sin ese plugin el intercambio no existe para nadie; null = no pide ninguno
 */
public record TradeDef(String id, Direction direction, List<ItemStackDef> costs, List<ItemStackDef> result,
                       int maxUses, String rarity, TradeKind kind, PriceDef price, StockRule stock,
                       SpecialDef special, Requirement requires, Map<String, Double> reputation,
                       String plugin)
        implements RPGContent {

    public TradeDef {
        costs = List.copyOf(costs);
        result = List.copyOf(result);
        reputation = Map.copyOf(reputation);
    }

    /** Sin plugin. */
    public TradeDef(String id, Direction direction, List<ItemStackDef> costs, List<ItemStackDef> result, int maxUses,
                    String rarity, TradeKind kind, PriceDef price, StockRule stock, SpecialDef special,
                    Requirement requires, Map<String, Double> reputation) {
        this(id, direction, costs, result, maxUses, rarity, kind, price, stock, special, requires, reputation, null);
    }
}
