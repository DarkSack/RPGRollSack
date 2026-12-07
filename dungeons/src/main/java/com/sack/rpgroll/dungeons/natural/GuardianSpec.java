package com.sack.rpgroll.dungeons.natural;

/**
 * Una entrada de {@code guardians:}. O bien {@code mobId} (criatura de RPGRoll-Mobs, con {@code fallback} vanilla
 * si no existe) o bien {@code entity} (un {@code EntityType} vanilla).
 */
public record GuardianSpec(String mobId, String entity, String fallback, int amount) {
}
