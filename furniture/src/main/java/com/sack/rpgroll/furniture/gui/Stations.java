package com.sack.rpgroll.furniture.gui;

import com.sack.rpgroll.common.lang.LangManager;

/** El nombre de un carpintero: {@code station.<id>} del idioma o, si es uno propio sin traducir, su id. */
public final class Stations {

    private Stations() {
    }

    public static String name(LangManager lang, String station) {
        String key = "station." + station;
        String name = lang.raw(key);
        if (!name.equals(key) || station.isBlank()) {
            return station.isBlank() ? station : name;
        }
        return Character.toUpperCase(station.charAt(0)) + station.substring(1).replace('_', ' ');
    }
}
