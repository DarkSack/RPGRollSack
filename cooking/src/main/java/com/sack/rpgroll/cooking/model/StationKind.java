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
    SMOKER(Group.OVEN, Heat.NONE), BARREL(Group.TIME, Heat.NONE), BANQUET(Group.BANQUET, Heat.NONE),
    PANTRY(Group.PANTRY, Heat.NONE), COUNTER(Group.TOP, Heat.NONE), TABLE(Group.TOP, Heat.NONE),
    PLANTER(Group.GARDEN, Heat.NONE), TRELLIS(Group.GARDEN, Heat.NONE), GREENHOUSE(Group.GARDEN, Heat.NONE);

    /** Las que comparten menú. {@code TOP}: encimeras y mesas, que solo sostienen. {@code GARDEN}: las del huerto. */
    public enum Group { HAND, FIRE, OVEN, TIME, PRESS, SINK, BANQUET, PANTRY, TOP, GARDEN }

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

    /** Tiene recetas. */
    public boolean cooks() {
        return group != Group.SINK && group != Group.PANTRY && group != Group.TOP && group != Group.GARDEN;
    }

    /** Forma parte de una cocina. Las mesas de restaurante son del comedor. */
    public boolean kitchen() {
        return this != TABLE && group != Group.GARDEN;
    }

    /** Un clic es para lo que se lleve en la mano o para la planta que tenga encima. */
    public boolean passive() {
        return this == PLANTER || this == TRELLIS;
    }

    /** Encima se sirven platos, como en cualquier mesa. */
    public boolean surface() {
        return group == Group.TOP;
    }

    /** Los montones que guarda. */
    public int slots() {
        return this == PANTRY ? 27 : 9;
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
