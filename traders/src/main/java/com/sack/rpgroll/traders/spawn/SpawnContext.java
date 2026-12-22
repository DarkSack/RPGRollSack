package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.SpawnConditions.Weather;

import java.time.DayOfWeek;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Cómo está el mundo alrededor de un jugador.
 *
 * @param structures las que hay cerca, en lo ya cargado
 * @param worldTick  0 a 23999; 0 = 06:00
 * @param factionAtLeast ¿tiene el jugador con esa facción ese nivel, o uno mejor?
 * @param season     la de ahí; null = no se sabe
 */
public record SpawnContext(String world, String environment, String biome, Set<String> structures, int worldTick,
                           DayOfWeek day, Weather weather, int onlinePlayers, Predicate<String> hasPermission,
                           BiPredicate<String, String> factionAtLeast, String season) {
}
