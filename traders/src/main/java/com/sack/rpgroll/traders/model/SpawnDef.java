package com.sack.rpgroll.traders.model;

import java.time.Duration;

/**
 * @param lifetime null = la de spawn.yml
 * @param summon   solo en SUMMONED; si no, null
 * @param event    solo en EVENT, el evento del mundo que lo trae; si no, null
 */
public record SpawnDef(SpawnType type, SpawnConditions conditions, String rarity, Duration lifetime,
                       SummonDef summon, String event) {
}
