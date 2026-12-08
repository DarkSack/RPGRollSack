package com.sack.rpgroll.combat.mastery;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Los topes de experiencia de un jugador: cada objetivo da como mucho su tope y en un minuto no se gana más de
 * {@code perMinute}. Así pegarle sin parar a algo que se cura o encerrar criaturas no sube la maestría.
 */
public final class XpLimiter {

    /** Cuánto se recuerda lo que dio un objetivo. */
    public static final long TARGET_MEMORY_MS = 10 * 60_000;
    private static final long MINUTE_MS = 60_000;

    private record Given(double xp, long at) {
    }

    private final double perMinute;
    private final Map<UUID, Given> targets = new HashMap<>();
    private final Deque<Given> minute = new ArrayDeque<>();
    private double inMinute;

    public XpLimiter(double perMinute) {
        this.perMinute = perMinute;
    }

    /** @return la experiencia que sí se da, entre 0 y {@code amount} */
    public double grant(UUID target, double amount, double targetCap, long now) {

        while (!minute.isEmpty() && now - minute.peekFirst().at() >= MINUTE_MS) {
            inMinute -= minute.pollFirst().xp();
        }
        for (Iterator<Given> it = targets.values().iterator(); it.hasNext(); ) {
            if (now - it.next().at() > TARGET_MEMORY_MS) {
                it.remove();
            }
        }
        Given before = targets.get(target);
        double fromTarget = before == null ? 0 : before.xp();
        double granted = Math.max(0, Math.min(amount, Math.min(targetCap - fromTarget, perMinute - inMinute)));
        if (granted > 0) {
            targets.put(target, new Given(fromTarget + granted, now));
            minute.addLast(new Given(granted, now));
            inMinute += granted;
        }
        return granted;
    }
}
