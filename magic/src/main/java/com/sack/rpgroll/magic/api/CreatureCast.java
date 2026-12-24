package com.sack.rpgroll.magic.api;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Un hechizo lanzado por una criatura. No gasta maná ni tiene espera, no toca bloques, no ejecuta comandos y solo alcanza a los
 * jugadores que diga quien lo pide.
 *
 * @param aim     a dónde va; no se mueve aunque el objetivo se aparte
 * @param fromAim el hechizo empieza en {@code aim} y no en la criatura
 * @param power   multiplica su daño y su cura
 * @param victims a quién puede alcanzar; se pregunta en cada golpe
 * @param damage  cómo se hace el daño, ya con la resistencia mágica descontada
 */
public record CreatureCast(LivingEntity caster, Location aim, boolean fromAim, double power,
        Predicate<Player> victims, BiConsumer<Player, Double> damage) {
}
