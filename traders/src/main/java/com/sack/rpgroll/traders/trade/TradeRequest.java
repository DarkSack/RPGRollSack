package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;

import java.util.UUID;

public record TradeRequest(TraderVisit visit, TradeDef trade, Customer customer, UUID quoteId,
                           TradeInventory inventory) {
}
