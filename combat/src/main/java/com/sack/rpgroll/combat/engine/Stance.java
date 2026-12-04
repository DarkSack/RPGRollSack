package com.sack.rpgroll.combat.engine;

/** Cómo se mueve el jugador al hacer clic. */
public record Stance(boolean sneaking, boolean sprinting, boolean airborne, double fallDistance) {
}
