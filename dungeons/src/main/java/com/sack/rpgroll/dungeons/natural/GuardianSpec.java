package com.sack.rpgroll.dungeons.natural;

/**
 * Una entrada de {@code guardians:}. O bien {@code mobId} (criatura de RPGRoll-Mobs, con {@code fallback} vanilla
 * si no existe) o bien {@code entity} (un {@code EntityType} vanilla).
 *
 * @param burnsInDay si arde al sol, como un zombi o un esqueleto cualquiera
 */
public record GuardianSpec(String mobId, String entity, String fallback, int amount, boolean burnsInDay) {

    public GuardianSpec(String mobId, String entity, String fallback, int amount) {
        this(mobId, entity, fallback, amount, false);
    }
}
