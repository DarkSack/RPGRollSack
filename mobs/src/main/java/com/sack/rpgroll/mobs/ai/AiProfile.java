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
        STALK,
        /** Da vueltas alrededor a {@code move.circle} y entra a pegar a ratos. */
        ORBIT
    }

    /**
     * @param sight 0: el {@code aggro-range} de la criatura
     * @param track al perderlo de vista, busca hacia donde iba
     */
    public record Senses(double sight, double fov, double hearing, long noticeMillis, long memoryMillis, boolean track) {
    }

    /** Cuánto pesa cada cosa al elegir a quién atacar. {@code healing}: que esté comiendo o bebiendo. */
    public record Target(double distance, double damage, double weak, double healing, long stickMillis) {
    }

    /**
     * @param restMillis  en {@link Style#FLANK}, lo que se aparta después de pegar; en {@link Style#ORBIT}, lo que dura cada
     *                    entrada
     * @param dodgeMillis lo que tarda en poder volver a saltar a un lado cuando le apuntan; 0, no esquiva
     * @param intercept   cuánto se adelanta a quien huye de lado: 0, va a donde está; 1, a donde estará
     */
    public record Move(double min, double speed, double retreatSpeed, double circle, boolean flankShield, boolean zigzag,
            long restMillis, long patienceMillis, long dodgeMillis, double intercept) {
    }

    /**
     * @param attackers cuántos atacan a la vez al mismo; 0, todos
     * @param surround  entra por el lado con menos compañeras
     * @param surroundSpeed cuánto corre mientras va a ese lado, sobre su velocidad de siempre
     */
    public record Group(double alert, int attackers, long turnMillis, boolean protect, boolean surround,
            double surroundSpeed) {
    }

    /** @param health por debajo de esta parte de su vida (0-1); 0, nunca */
    public record Flee(double health, long forMillis, int times) {
    }

    /** @param leap altura a la que llega de un salto; 0, no salta */
    public record Stuck(long afterMillis, double leap, boolean cover) {
    }

    /** El mismo, con esa zona. */
    AiProfile withHome(double radius) {
        return new AiProfile(id, style, senses, target, move, group, flee, stuck, radius, avoidBlasts, warnings);
    }

}
