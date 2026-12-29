package com.sack.rpgroll.cooking.integration;

import com.sack.rpgroll.cooking.crop.Season;
import com.sack.rpgroll.seasons.api.SeasonsAPI;
import org.bukkit.Location;

import java.util.Optional;

/** RPGRoll-Seasons. Antes de tocar esta clase hay que saber que está: importa las suyas. */
public final class SeasonsBridge {

    private SeasonsBridge() {
    }

    /** Vacío donde no hay estaciones. */
    public static Optional<Season> at(Location location) {
        return SeasonsAPI.isReady() ? SeasonsAPI.get().getCurrentSeason(location).flatMap(season -> Season.byId(season.id())) : Optional.empty();
    }
}
