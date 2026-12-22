package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.core.MobAction;

import java.util.List;

/**
 * Un ataque que se ve venir: marca su forma en el suelo, espera {@code warnTicks} y alcanza a quien siga dentro.
 *
 * @param atTarget la forma se pone bajo el objetivo y no en el jefe
 * @param size     radio, o largo en {@link Shape#LINE}
 * @param width    ancho de {@link Shape#LINE}
 * @param angle    abertura de {@link Shape#CONE}, en grados
 * @param inner    hueco seguro de {@link Shape#RING}
 * @param maxMarks jugadores que reciben marca en {@link Shape#MARKS}
 * @param start    acciones al empezar el aviso; {@code hit}, por cada alcanzado; {@code end}, una vez al acabar
 */
public record AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange,
        Shape shape, boolean atTarget, double size, double width, double angle, double inner, int maxMarks,
        int warnTicks, String particle, String sound, String animation, List<MobAction> start, List<MobAction> hit,
        List<MobAction> end) {

    public enum Shape {
        CIRCLE, CONE, LINE, RING, MARKS
    }

    public AttackDefinition {
        start = List.copyOf(start);
        hit = List.copyOf(hit);
        end = List.copyOf(end);
    }

}
