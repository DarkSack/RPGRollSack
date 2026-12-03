package com.sack.rpgroll.utilities.api;

/**
 * Una máquina de recetas: la expansión dice cómo es y la base pone el proceso, las mejoras, las caras y los menús.
 *
 * @param id                   como el de un {@link DeviceType}; su modelo encendido es {@code rpgroll_utilities:<id>_on}
 * @param tier                 1 a 3: búfer y transferencia de ese nivel de energy.yml
 * @param inputSlots           ranuras de entrada, de 1 a 6; también el máximo de ingredientes de una receta
 * @param outputSlots          ranuras de salida, de 1 a 6
 * @param oneSlotPerIngredient cada ingrediente ocupa una sola ranura, para que uno no llene el sitio de los demás
 */
public record MachineSpec(String id, int tier, int inputSlots, int outputSlots, boolean oneSlotPerIngredient) {
    public MachineSpec {
        if (tier < 1 || tier > 3) throw new IllegalArgumentException("nivel de máquina no válido: " + tier);
        if (inputSlots < 1 || inputSlots > 6) throw new IllegalArgumentException("entradas no válidas: " + inputSlots);
        if (outputSlots < 1 || outputSlots > 6) throw new IllegalArgumentException("salidas no válidas: " + outputSlots);
    }

    /** Con las seis salidas, como en la 4A. */
    public MachineSpec(String id, int tier, int inputSlots, boolean oneSlotPerIngredient) {
        this(id, tier, inputSlots, 6, oneSlotPerIngredient);
    }
}
