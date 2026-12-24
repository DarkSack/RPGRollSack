package com.sack.rpgroll.mobs.ai;

import java.util.List;
import java.util.UUID;

/**
 * Lo que rodea a una criatura en un momento: todo lo que {@link Brain} necesita del servidor.
 *
 * @param health        parte de su vida, de 0 a 1
 * @param sight         hasta dónde ve
 * @param ranged        ataca a distancia por sí misma
 * @param ownSenses     ve y oye según su perfil; si no, parte del objetivo que elige el juego
 * @param controllable  no va montada, atada, dormida ni escondida
 * @param attacking     está avisando un ataque
 * @param arena         pelea de altar: los candidatos son los de la arena
 * @param hunting       pelea en una sala: sabe dónde están los del grupo, pero sigue su forma de pelear
 * @param moving        se ha movido desde la última vez
 * @param blocked       no tiene camino hasta su objetivo
 * @param vanillaTarget el jugador al que ataca según el juego, o {@code null}
 * @param blasts        explosiones a punto de ocurrir
 */
public record Situation(Vec self, double yaw, double health, double sight, boolean ranged, boolean ownSenses,
        boolean controllable, boolean attacking, boolean arena, boolean hunting, boolean moving, boolean blocked,
        UUID vanillaTarget, List<Candidate> candidates, List<Ally> allies, List<Vec> blasts) {

    /**
     * Un jugador al que se puede atacar.
     *
     * @param visible hay línea de visión, mire hacia donde mire la criatura
     * @param loud    corre, pega, rompe o come
     */
    public record Candidate(UUID id, Vec at, double yaw, boolean visible, boolean loud, double health,
            boolean blocking, boolean aiming, boolean eating) {
    }

    /** Otra criatura de su bando, y a quién ataca ({@code null} = a nadie). */
    public record Ally(UUID id, Vec at, boolean ranged, double health, UUID target) {
    }

    /** No necesita ver a nadie para saber dónde está. */
    boolean aware() {
        return arena || hunting;
    }

    public Candidate candidate(UUID id) {
        for (Candidate candidate : candidates) {
            if (candidate.id().equals(id)) {
                return candidate;
            }
        }
        return null;
    }

}
