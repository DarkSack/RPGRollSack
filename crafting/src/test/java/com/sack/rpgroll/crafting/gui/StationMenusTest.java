package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.station.CustomStation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StationMenusTest {

    private static CustomStation station(int fuel, int output, Integer... ingredients) {
        return new CustomStation("forja", "Forja", "ANVIL", "ANVIL", 27, List.of(ingredients), fuel, output, true, "Forja",
                Set.of(), List.of(), 1, List.of(), 0, 0, "forja", false);
    }

    @Test
    void everySlotOfTheYamlGetsItsMarkInItsPlace() {
        // Columna 1 de la fila 0, columna 0 de la fila 1 y columna 8 de la fila 2.
        assertEquals("\uf811\ue010\uf821" + "\uf810\ue021\uf820" + "\uf818\ue032\uf828",
                StationMenus.marks(station(9, 26, 1), 27));
    }

    @Test
    void whatIsOutsideTheWindowIsNotMarked() {
        assertEquals("\uf810\ue010\uf820", StationMenus.marks(station(-1, 30, 0, 40), 27));
    }
}
