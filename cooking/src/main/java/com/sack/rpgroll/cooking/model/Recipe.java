package com.sack.rpgroll.cooking.model;

import java.util.List;

/**
 * Una receta de estación, por tanda.
 *
 * @param water           medidas de agua (un cubo son 3)
 * @param milk            medidas de leche
 * @param utensil         tipo de utensilio que gasta un uso, o null
 * @param vessel          recipiente que gasta cada unidad que sale, o null
 * @param byproduct       lo que sobra, o null
 */
public record Recipe(String id, StationKind station, List<Part> parts, int water, int milk, ItemRef output, int amount,
        int ticks, Heat heat, String utensil, ItemRef vessel, ItemRef byproduct, int byproductAmount) {

    public static final int MAX_PARTS = 6;
    /** Medidas que caben en una estación, de agua y de leche. */
    public static final int TANK = 12;

    public Recipe {
        parts = List.copyOf(parts);
    }

    public Recipe withParts(List<Part> newParts) {
        return new Recipe(id, station, newParts, water, milk, output, amount, ticks, heat, utensil, vessel, byproduct,
                byproductAmount);
    }
}
