package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.crop.Greenhouse;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

/** El invernadero: si está cerrado, qué le falta y qué hay dentro. Se vuelve a mirar cada segundo mientras está abierto. */
public final class GreenhouseMenu extends CookingMenu {

    static final String ID = "greenhouse";
    static final int STATE = 4;
    static final int SIZE = 10;
    static final int GLASS = 12;
    static final int PLANTS = 14;
    static final int ABOUT = 16;
    static final int CLOSE = 22;

    private final Station station;

    public GreenhouseMenu(Player player, CookingServices s, Station station) {
        super(player, s, ID, s.name(ItemRef.own(StationKind.GREENHOUSE.id())), 3);
        this.station = station;
    }

    @Override
    public void build() {
        clear();
        Greenhouse house = s.greenhouses().look(station.block());
        boolean on = s.crops().advanced().greenhouse();
        setItem(STATE, MenuIcons.icon(on && house.closed() ? Material.LIME_DYE : Material.RED_DYE,
                text(!on ? "greenhouse.disabled" : house.closed() ? "greenhouse.works" : "greenhouse.fails"),
                !on ? List.of() : List.of(problem(house))));
        setItem(SIZE, MenuIcons.icon(Material.SCAFFOLDING, house.closed()
                ? text("greenhouse.size", "width", house.width(), "depth", house.depth(), "height", house.height()) : text("greenhouse.no_size"),
                List.of(text("greenhouse.size_about", "side", Greenhouse.SIDE, "height", Greenhouse.HEIGHT))));
        setItem(GLASS, MenuIcons.icon(Material.GLASS, house.closed() || house.state() == Greenhouse.State.WALLS
                ? text("greenhouse.glass", "percent", house.glass()) : text("greenhouse.no_glass"),
                List.of(text("greenhouse.glass_about", "percent", Greenhouse.GLASS), text("greenhouse.roof_about"))));
        long plants = house.inside().stream().map(s.crops()::at).flatMap(Optional::stream).map(spot -> spot.block()).distinct().count();
        setItem(PLANTS, MenuIcons.icon(Material.WHEAT_SEEDS, text("greenhouse.plants", "count", plants), List.of()));
        setItem(ABOUT, MenuIcons.icon(Material.SUNFLOWER, text("greenhouse.about"), List.of(text("greenhouse.about_climate"),
                text("greenhouse.about_place"))));
        button(CLOSE, Material.BARRIER, "general.close");
    }

    private Component problem(Greenhouse house) {
        return switch (house.state()) {
            case CLOSED -> text("greenhouse.closed");
            case OPEN -> house.where() == null ? text("greenhouse.large", "side", Greenhouse.SIDE, "height", Greenhouse.HEIGHT)
                    : at("greenhouse.hole", house);
            case ROOF -> at("greenhouse.roof", house);
            case WALLS -> text("greenhouse.walls", "percent", house.glass());
            case UNLOADED -> text("greenhouse.unloaded");
        };
    }

    private Component at(String key, Greenhouse house) {
        return text(key, "x", house.where().getX(), "y", house.where().getY(), "z", house.where().getZ());
    }

    public void tick() {
        if (s.stations().at(station.block()).filter(now -> now == station).isEmpty()) {
            player.closeInventory();
        } else {
            build();
        }
    }

    @Override
    void clicked(int slot) {
        if (slot == CLOSE) {
            close();
        }
    }
}
