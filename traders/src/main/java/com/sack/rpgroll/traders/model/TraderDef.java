package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Map;

public record TraderDef(String id, String displayName, String category, String faction, int level,
                        StockRule stock, List<String> tradeIds, Map<String, List<String>> dialogue)
        implements RPGContent {

    public TraderDef {
        tradeIds = List.copyOf(tradeIds);
        dialogue = Map.copyOf(dialogue);
    }
}
