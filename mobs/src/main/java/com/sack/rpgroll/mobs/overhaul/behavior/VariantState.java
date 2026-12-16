package com.sack.rpgroll.mobs.overhaul.behavior;

import java.util.HashMap;
import java.util.Map;

/** Estado en memoria de una variante viva: cooldowns de habilidad y última pasada periódica. */
final class VariantState {

    private final Map<String, Long> cooldowns = new HashMap<>();
    private long lastPeriodic;
    private long lastShield;

    boolean onCooldown(String skillId, long cooldownMillis, long now) {
        Long last = cooldowns.get(skillId);
        return last != null && now - last < cooldownMillis;
    }

    void markUsed(String skillId, long now) {
        cooldowns.put(skillId, now);
    }

    boolean periodicDue(long intervalMillis, long now) {
        return now - lastPeriodic >= intervalMillis;
    }

    void markPeriodic(long now) {
        lastPeriodic = now;
    }

    long lastShield() {
        return lastShield;
    }

    void markShield(long now) {
        lastShield = now;
    }

}
