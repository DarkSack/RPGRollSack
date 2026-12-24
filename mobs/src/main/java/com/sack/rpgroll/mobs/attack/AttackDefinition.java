package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.core.MobAction;

import java.util.List;
import java.util.Map;

/**
 * Un ataque que se ve venir: marca su forma en el suelo, espera {@code warnTicks} y alcanza a quien siga dentro.
 *
 * @param atTarget la forma se pone bajo el objetivo y no en el jefe
 * @param size     radio, o largo en {@link Shape#LINE}
 * @param width    ancho de {@link Shape#LINE}
 * @param angle    abertura de {@link Shape#CONE}, en grados
 * @param inner    hueco seguro de {@link Shape#RING}
 * @param maxMarks jugadores que reciben marca en {@link Shape#MARKS}
 * @param scatter  marcas sueltas de más alrededor del objetivo, en {@link Shape#MARKS}
 * @param when     por cuánto se multiplica su peso en cada situación ({@link Moment.Fact}); vacío, según su forma
 * @param then     el que puede encadenar, en una fase con {@code combo}, o {@code null}
 * @param lead     cuánto se adelanta a quien se mueve: 0, a donde está; 1, a donde estará al acabar el aviso
 * @param stage    dónde tiene que estar para usarlo
 * @param start    acciones al empezar el aviso; {@code hit}, por cada alcanzado; {@code end}, una vez al acabar
 */
public record AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange,
        Shape shape, boolean atTarget, double size, double width, double angle, double inner, int maxMarks,
        int warnTicks, String particle, String sound, String animation, List<MobAction> start, List<MobAction> hit,
        List<MobAction> end, Map<String, Double> when, String then, int scatter,
        double lead, Where stage) {

    public enum Shape {
        CIRCLE, CONE, LINE, RING, MARKS,
        /** Al revés: alcanza a toda la arena menos a quien esté en un refugio. */
        SAFE
    }

    /** Clave {@code while}. */
    public enum Where {
        GROUND, AIR, ANY
    }

    public AttackDefinition {
        start = List.copyOf(start);
        hit = List.copyOf(hit);
        end = List.copyOf(end);
        when = Map.copyOf(when);
    }

    /** En el suelo. */
    public AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange,
            Shape shape, boolean atTarget, double size, double width, double angle, double inner, int maxMarks,
            int warnTicks, String particle, String sound, String animation, List<MobAction> start, List<MobAction> hit,
            List<MobAction> end, Map<String, Double> when, String then, int scatter, double lead) {
        this(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle, inner, maxMarks,
                warnTicks, particle, sound, animation, start, hit, end, when, then, scatter, lead, Where.GROUND);
    }

    /** Apunta a donde está. */
    public AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange,
            Shape shape, boolean atTarget, double size, double width, double angle, double inner, int maxMarks,
            int warnTicks, String particle, String sound, String animation, List<MobAction> start, List<MobAction> hit,
            List<MobAction> end, Map<String, Double> when, String then, int scatter) {
        this(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle, inner, maxMarks,
                warnTicks, particle, sound, animation, start, hit, end, when, then, scatter, 0);
    }

    /** Sin preferencias ni encadenado. */
    public AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange,
            Shape shape, boolean atTarget, double size, double width, double angle, double inner, int maxMarks,
            int warnTicks, String particle, String sound, String animation, List<MobAction> start, List<MobAction> hit,
            List<MobAction> end) {
        this(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle, inner, maxMarks,
                warnTicks, particle, sound, animation, start, hit, end, Map.of(), null, 0);
    }

    public AttackDefinition scatter(int marks) {
        return new AttackDefinition(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle,
                inner, maxMarks, warnTicks, particle, sound, animation, start, hit, end, when, then, marks, lead, stage);
    }

    public AttackDefinition lead(double share) {
        return new AttackDefinition(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle,
                inner, maxMarks, warnTicks, particle, sound, animation, start, hit, end, when, then, scatter, share, stage);
    }

    public AttackDefinition stage(Where where) {
        return new AttackDefinition(id, weight, cooldownMillis, minRange, maxRange, shape, atTarget, size, width, angle,
                inner, maxMarks, warnTicks, particle, sound, animation, start, hit, end, when, then, scatter, lead,
                where);
    }

}
