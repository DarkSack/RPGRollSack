package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;

/**
 * Una forma de pelear: un archivo de {@code ai/}. Qué significa cada número está explicado en {@code ai/brute.yml}.
 *
 * @param avoidBlasts se aparta de un creeper encendido y de la TNT
 * @param warnings    lo que el lector corrigió o no entendió
 */
public record AiProfile(String id, Style style, Senses senses, Target target, Move move, Group group, Flee flee,
        Stuck stuck, double homeRadius, boolean avoidBlasts, List<String> warnings) implements RPGContent {

    public enum Style {
        /** De frente. */
        CHARGE,
        /** A distancia: entre {@code move.min} y lo que alcance. */
        KEEP,
        /** Por la espalda, pega y se aparta. */
        FLANK,
        /** Se acerca por donde no miran, y de cerca va directo. */
        STALK
    }

    /** @param sight 0: el {@code aggro-range} de la criatura */
    public record Senses(double sight, double fov, double hearing, long noticeMillis, long memoryMillis) {
    }

    /** Cuánto pesa cada cosa al elegir a quién atacar. */
    public record Target(double distance, double damage, double weak, long stickMillis) {
    }

    /** @param restMillis en {@link Style#FLANK}, lo que se aparta después de pegar */
    public record Move(double min, double speed, double retreatSpeed, double circle, boolean flankShield, boolean zigzag,
            long restMillis, long patienceMillis) {
    }

    /** @param attackers cuántos atacan a la vez al mismo; 0, todos */
    public record Group(double alert, int attackers, long turnMillis, boolean protect) {
    }

    /** @param health por debajo de esta parte de su vida (0-1); 0, nunca */
    public record Flee(double health, long forMillis, int times) {
    }

    /** @param leap altura a la que llega de un salto; 0, no salta */
    public record Stuck(long afterMillis, double leap, boolean cover) {
    }

}
