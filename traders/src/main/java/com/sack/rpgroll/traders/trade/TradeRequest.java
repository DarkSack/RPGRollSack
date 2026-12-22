package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;

import java.util.UUID;

/**
 * @param customer con el descuento del cupón ya sumado
 * @param coupon   el cupón que se gasta con la operación, uno aunque sean varias unidades; null = ninguno
 */
public record TradeRequest(TraderVisit visit, TradeDef trade, Customer customer, UUID quoteId,
                           TradeInventory inventory, ItemRef coupon) {
}
