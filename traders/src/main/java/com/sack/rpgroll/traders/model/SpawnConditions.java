package com.sack.rpgroll.traders.model;

import java.time.DayOfWeek;
import java.util.Set;

/**
 * Qué tiene que cumplirse para aparecer; un conjunto vacío o un null no filtra.
 *
 * @param biomes     claves completas ({@code minecraft:plains}), como {@code structures}
 * @param maxLight   luz máxima del sitio; 15 = da igual
 * @param days       días reales, del reloj del servidor
 * @param permission la tiene que tener el jugador cerca del que aparece
 * @param factionNeed trato que tiene que tener ese jugador con la facción del comerciante
 * @param seasons    ids de RPGRoll-Seasons, en minúsculas; sin Seasons no se cumplen
 */
public record SpawnConditions(Set<String> worlds, Set<String> biomes, Set<String> environments,
                              Set<String> structures, Integer yMin, Integer yMax, int maxLight, HourRange hours,
                              Set<DayOfWeek> days, Set<Weather> weather, String permission, int minPlayers,
                              FactionNeed factionNeed, Set<String> seasons) {

    /** @param level id del nivel de reputación, o uno mejor */
    public record FactionNeed(String faction, String level) {
    }

    public enum Weather { CLEAR, RAIN, THUNDER }

    /** Horas del juego en ticks del día (06:00 = 0). Puede cruzar la medianoche; iguales = todo el día. */
    public record HourRange(int fromTick, int toTick) {

        public boolean contains(int tick) {
            if (fromTick == toTick) {
                return true;
            }
            return fromTick < toTick ? tick >= fromTick && tick < toTick : tick >= fromTick || tick < toTick;
        }
    }

    public boolean heightAllowed(int y) {
        return (yMin == null || y >= yMin) && (yMax == null || y <= yMax);
    }
}
