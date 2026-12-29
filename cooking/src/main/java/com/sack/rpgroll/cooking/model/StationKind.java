package com.sack.rpgroll.cooking.model;

import java.util.Locale;
import java.util.Optional;

/** Las estaciones. El id en minúsculas es el de su ítem y el de {@code station:} en las recetas. */
public enum StationKind {
    EVAPORATOR(Group.TIME, Heat.NONE), MILL(Group.TIME, Heat.NONE), MORTAR(Group.HAND, Heat.NONE),
    BOARD(Group.HAND, Heat.NONE), MIXER(Group.HAND, Heat.NONE), PREP(Group.HAND, Heat.NONE),
    PRESS(Group.PRESS, Heat.NONE), PAN(Group.FIRE, Heat.MEDIUM), POT(Group.FIRE, Heat.LOW),
    OVEN(Group.OVEN, Heat.NONE), GRILL(Group.FIRE, Heat.LOW), FERMENTER(Group.TIME, Heat.NONE),
    RACK(Group.TIME, Heat.NONE), FRIDGE(Group.TIME, Heat.NONE), SINK(Group.SINK, Heat.NONE),
    SMOKER(Group.OVEN, Heat.NONE), BARREL(Group.TIME, Heat.NONE), BANQUET(Group.BANQUET, Heat.NONE);

    /** Las que comparten menú. */
    public enum Group { HAND, FIRE, OVEN, TIME, PRESS, SINK, BANQUET }

    private final Group group;
    private final Heat heat;

    StationKind(Group group, Heat heat) {
        this.group = group;
        this.heat = heat;
    }

    public Group group() {
        return group;
    }

    /** El calor que piden sus recetas si no dicen otro. */
    public Heat defaultHeat() {
        return heat;
    }

    /** Gasta combustible propio en vez de tomar el calor de abajo. */
    public boolean burnsFuel() {
        return group == Group.OVEN;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<StationKind> byId(String id) {
        for (StationKind kind : values()) {
            if (kind.id().equals(id)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
