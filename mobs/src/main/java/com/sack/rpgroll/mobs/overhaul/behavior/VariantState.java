package com.sack.rpgroll.mobs.overhaul.behavior;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Estado en memoria de una variante viva: cooldowns de habilidad y última pasada periódica. */
final class VariantState {

    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Set<String> running = new HashSet<>();
    private long lastPeriodic;
    private long lastShield;
    private long nextAmbient;

    boolean onCooldown(String skillId, long cooldownMillis, long now) {
        Long last = cooldowns.get(skillId);
        return last != null && now - last < cooldownMillis;
    }

    void markUsed(String skillId, long now) {
        cooldowns.put(skillId, now);
    }

    /** false si la habilidad ya se está ejecutando (su propio daño volvió a dispararla). */
    boolean begin(String skillId) {
        return running.add(skillId);
    }

    void end(String skillId) {
        running.remove(skillId);
    }

    boolean periodicDue(long intervalMillis, long now) {
        return now - lastPeriodic >= intervalMillis;
    }

    void markPeriodic(long now) {
        lastPeriodic = now;
    }

    /** ¿Toca el sonido de ambiente? El siguiente, entre la mitad y vez y media de {@code everyMillis}. */
    boolean ambientDue(long everyMillis, long now, double roll) {
        boolean due = nextAmbient != 0 && now >= nextAmbient;
        if (due || nextAmbient == 0) {
            nextAmbient = now + (long) (everyMillis * (0.5 + roll));
        }
        return due;
    }

    long lastShield() {
        return lastShield;
    }

    void markShield(long now) {
        lastShield = now;
    }

}
