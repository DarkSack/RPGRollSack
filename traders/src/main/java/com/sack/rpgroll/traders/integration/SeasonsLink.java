package com.sack.rpgroll.traders.integration;

import com.sack.rpgroll.seasons.api.SeasonsAPI;
import com.sack.rpgroll.seasons.core.Season;

import org.bukkit.Location;

import java.util.Locale;
import java.util.Optional;

/** La estación de RPGRoll-Seasons. Solo se carga si el plugin está activo. */
public final class SeasonsLink {

    private SeasonsLink() {
    }

    /** Su id en minúsculas; vacío si Seasons está recargando o no tiene ninguna ahí, o si el mundo ya se descargó. */
    public static Optional<String> season(Location at) {
        if (at == null) {
            return Optional.empty();
        }
        try {
            return at.getWorld() != null && SeasonsAPI.isReady() ? SeasonsAPI.get().getCurrentSeason(at).map(Season::id)
                    .map(id -> id.toLowerCase(Locale.ROOT)) : Optional.empty();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
