package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.station.Station;
import org.bukkit.entity.Player;

/** El menú de cada estación. */
public final class Stations {

    private Stations() {
    }

    public static void open(Player player, CookingServices s, Station station) {
        switch (station.state().kind()) {
            case PANTRY -> new PantryMenu(player, s, station).open();
            case COUNTER, SINK -> new KitchenMenu(player, s, station).open();
            case TABLE -> s.restaurants().forTable(station).ifPresentOrElse(r -> new CardMenu(player, s, station, r).open(),
                    () -> s.lang().send(player, "restaurant.no_table", "range", s.restaurants().rules().range()));
            case GREENHOUSE -> new GreenhouseMenu(player, s, station).open();
            default -> new StationMenu(player, s, station).open();
        }
    }
}
