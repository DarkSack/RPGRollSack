package com.sack.rpgroll.traders.model;

import java.time.Duration;

/**
 * @param lifetime null = la de spawn.yml
 * @param summon   solo en SUMMONED; si no, null
 */
public record SpawnDef(SpawnType type, SpawnConditions conditions, String rarity, Duration lifetime,
                       SummonDef summon) {
}
