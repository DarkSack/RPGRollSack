package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Map;

/**
 * @param rotation null = siempre ofrece lo mismo
 * @param spawn    null = no aparece en el mundo (solo con {@code /rpgtraders})
 * @param board    su tablero de encargos, de {@code contracts.yml}; null = no tiene
 * @param talk     lo que se le puede preguntar; vacía = no tiene conversación
 */
public record TraderDef(String id, String displayName, String category, String faction, int level,
                        StockRule stock, List<String> tradeIds, RotationDef rotation,
                        Map<String, List<String>> dialogue,
                        BodyDef body, BodyDef fallbackBody, SpawnDef spawn, String board,
                        List<TalkDef> talk)
        implements RPGContent {

    public TraderDef {
        tradeIds = List.copyOf(tradeIds);
        dialogue = Map.copyOf(dialogue);
        talk = List.copyOf(talk);
    }

    /** Uno sin conversación. */
    public TraderDef(String id, String displayName, String category, String faction, int level, StockRule stock,
                     List<String> tradeIds, RotationDef rotation, Map<String, List<String>> dialogue, BodyDef body,
                     BodyDef fallbackBody, SpawnDef spawn, String board) {
        this(id, displayName, category, faction, level, stock, tradeIds, rotation, dialogue, body, fallbackBody, spawn, board,
                List.of());
    }
}
