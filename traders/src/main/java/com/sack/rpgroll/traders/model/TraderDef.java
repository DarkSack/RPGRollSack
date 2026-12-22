package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Map;

/**
 * @param rotation null = siempre ofrece lo mismo
 * @param spawn    null = no aparece en el mundo (solo con {@code /rpgtraders})
 * @param board    su tablero de encargos, de {@code contracts.yml}; null = no tiene
 * @param talk     lo que se le puede preguntar; vacía = no tiene conversación
 * @param biomeBodies el cuerpo que lleva en ciertos biomas, por su clave; en los demás, {@code body}
 * @param enabled  falso = apagado desde el editor: ni atiende ni aparece, pero conserva su archivo
 * @param icon     con qué se le reconoce en las listas; null = con lo primero que ofrece
 */
public record TraderDef(String id, String displayName, String category, String faction, int level,
                        StockRule stock, List<String> tradeIds, RotationDef rotation,
                        Map<String, List<String>> dialogue,
                        BodyDef body, BodyDef fallbackBody, SpawnDef spawn, String board,
                        List<TalkDef> talk, Map<String, BodyDef> biomeBodies, boolean enabled,
                        ItemRef icon)
        implements RPGContent {

    public TraderDef {
        tradeIds = List.copyOf(tradeIds);
        dialogue = Map.copyOf(dialogue);
        talk = List.copyOf(talk);
        biomeBodies = Map.copyOf(biomeBodies);
    }

    /** Sin icono propio. */
    public TraderDef(String id, String displayName, String category, String faction, int level, StockRule stock,
                     List<String> tradeIds, RotationDef rotation, Map<String, List<String>> dialogue, BodyDef body,
                     BodyDef fallbackBody, SpawnDef spawn, String board, List<TalkDef> talk,
                     Map<String, BodyDef> biomeBodies, boolean enabled) {
        this(id, displayName, category, faction, level, stock, tradeIds, rotation, dialogue, body, fallbackBody, spawn, board,
                talk, biomeBodies, enabled, null);
    }

    /** Uno encendido, sin conversación ni cuerpos por bioma. */
    public TraderDef(String id, String displayName, String category, String faction, int level, StockRule stock,
                     List<String> tradeIds, RotationDef rotation, Map<String, List<String>> dialogue, BodyDef body,
                     BodyDef fallbackBody, SpawnDef spawn, String board) {
        this(id, displayName, category, faction, level, stock, tradeIds, rotation, dialogue, body, fallbackBody, spawn, board,
                List.of(), Map.of(), true);
    }

    /** El mismo con otro nombre. */
    public TraderDef named(String name) {
        return new TraderDef(id, name, category, faction, level, stock, tradeIds, rotation, dialogue, body, fallbackBody, spawn,
                board, talk, biomeBodies, enabled, icon);
    }

    /** @param biome {@code minecraft:desert} */
    public BodyDef bodyAt(String biome) {
        return biomeBodies.getOrDefault(biome, body);
    }
}
