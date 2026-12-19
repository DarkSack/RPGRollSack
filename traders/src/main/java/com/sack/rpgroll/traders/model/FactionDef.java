package com.sack.rpgroll.traders.model;

import com.sack.rpgroll.common.content.RPGContent;

/** @param ascension la facción de RPGRoll-Ascension a la que pertenece; null = ninguna */
public record FactionDef(String id, String displayName, String ascension) implements RPGContent {
}
