package com.sack.rpgroll.mobs.listener;

/**
 * Decide si la IA propia debe dar el golpe cuerpo a cuerpo (M02). Un mob
 * cuyo tipo base ya ataca (zombi, esqueleto, creeper…) no muerde además
 * de su ataque vanilla, salvo que la definición lo pida con {@code ai.melee}.
 */
public final class MeleePolicy {

    private MeleePolicy() {
    }

    public static boolean shouldMelee(boolean hasNativeAttack, Boolean override) {
        return override != null ? override : !hasNativeAttack;
    }

    public static boolean ready(long lastHitMillis, long nowMillis, long cooldownMillis) {
        return nowMillis - lastHitMillis >= cooldownMillis;
    }

}
