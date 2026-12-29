package com.sack.rpgroll.cooking.model;

/** Qué es un ítem de Cooking. */
public enum ItemKind {
    /** Se cosecha o se encuentra: no tiene receta. */
    RAW,
    /** Preparación intermedia. */
    PREP, FOOD, DRINK, VESSEL, UTENSIL, STATION, BOOK, SEED,
    /** Compost y abonos: se hacen como un plato y se gastan en un cultivo. */
    FERTILIZER,
    /** Se come por porciones y solo servido en una mesa. */
    FEAST,
    /** Enseña una receta a quien la lee. */
    PAGE,
    /** La bolsa de ingredientes. */
    BAG, APRON, GLOVES;

    public boolean edible() {
        return this == FOOD || this == DRINK || this == FEAST;
    }

    /** Se consigue sin una receta de estación: cosechando o en la mesa de crafteo. */
    public boolean obtainable() {
        return this != PREP && this != FERTILIZER && !edible();
    }
}
