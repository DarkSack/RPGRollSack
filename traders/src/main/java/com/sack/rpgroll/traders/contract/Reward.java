package com.sack.rpgroll.traders.contract;

import com.sack.rpgroll.traders.model.ItemStackDef;

import java.util.List;
import java.util.Map;

/**
 * @param currency   id de moneda de Economy; null = la moneda por defecto (o la de Vault)
 * @param reputation puntos por id de comerciante o facción
 */
public record Reward(double money, String currency, List<ItemStackDef> items, Map<String, Double> reputation) {
}
