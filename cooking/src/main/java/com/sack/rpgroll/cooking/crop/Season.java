package com.sack.rpgroll.cooking.crop;

import java.util.Locale;
import java.util.Optional;

/** Las estaciones del año que entienden los cultivos, con el id que les da RPGRoll-Seasons. */
public enum Season {
    SPRING, SUMMER, AUTUMN, WINTER;

    /** Vacío si es una inventada por el servidor: no cambia nada. */
    public static Optional<Season> byId(String id) {
        for (Season season : values()) {
            if (season.name().toLowerCase(Locale.ROOT).equals(id)) {
                return Optional.of(season);
            }
        }
        return Optional.empty();
    }
}
