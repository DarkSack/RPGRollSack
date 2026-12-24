package com.sack.rpgroll.mobs.parts;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Un ataque cuenta una vez, por muchas partes que alcance: un barrido o una explosión no hacen daño por cada una. */
public final class Hits {

    /** Lo que se recuerda un proyectil: una flecha con perforación pasa por varias partes. */
    private static final int REMEMBERED = 100;

    private final Map<UUID, Integer> seen = new HashMap<>();

    /** @param projectile el que ha dado, o {@code null} si ha pegado {@code attacker} */
    public boolean first(UUID attacker, UUID projectile, int tick) {
        seen.values().removeIf(at -> tick - at > REMEMBERED);
        Integer before = seen.put(projectile != null ? projectile : attacker, tick);
        return before == null || projectile == null && before != tick;
    }

}
