package com.sack.rpgroll.combat.model;

/**
 * Lo que un golpe le pone a su objetivo.
 *
 * @param effect    id de un estado de RPGRoll-Effects, o null si es una poción
 * @param potion    clave vanilla de una poción ({@code slowness}), o null si es un estado
 * @param chance    probabilidad, de 0 a 1
 * @param ticks     duración de la poción
 * @param amplifier nivel de la poción, desde 0
 */
public record OnHit(String effect, String potion, double chance, int ticks, int amplifier) {
}
