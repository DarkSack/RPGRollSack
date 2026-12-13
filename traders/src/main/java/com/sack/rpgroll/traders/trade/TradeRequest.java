package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;

import java.util.UUID;

public record TradeRequest(UUID player, TraderDef trader, TradeDef trade, UUID quoteId, TradeInventory inventory) {
}
