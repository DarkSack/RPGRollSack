package com.sack.rpgroll.utilities.api;

import java.util.List;

/**
 * Una máquina de recetas: la expansión dice cómo es y la base pone el proceso, las mejoras, las caras y los menús.
 *
 * @param id                   como el de un {@link DeviceType}; su modelo encendido es {@code rpgroll_utilities:<id>_on}
 * @param tier                 1 a 3: búfer y transferencia de ese nivel de energy.yml
 * @param inputSlots           ranuras de entrada, de 1 a 6; también el máximo de ingredientes de una receta
 * @param outputSlots          ranuras de salida, de 1 a 6
 * @param oneSlotPerIngredient cada ingrediente ocupa una sola ranura, para que uno no llene el sitio de los demás
 * @param tanks                sus cuatro depósitos, con índices fijos: 0 y 1 de entrada, 2 y 3 de salida; capacidad 0 = no
 *                             lo tiene
 */
public record MachineSpec(String id, int tier, int inputSlots, int outputSlots, boolean oneSlotPerIngredient,
                          List<TankSpec> tanks) {
    /** Los papeles de los cuatro depósitos, por índice. */
    private static final List<FluidRole> ROLES = List.of(FluidRole.INPUT, FluidRole.INPUT, FluidRole.OUTPUT, FluidRole.OUTPUT);
    private static final List<TankSpec> NO_TANKS = ROLES.stream().map(r -> new TankSpec(r, 0)).toList();

    public MachineSpec {
        tanks = List.copyOf(tanks);
        if (!tanks.stream().map(TankSpec::role).toList().equals(ROLES)) throw new IllegalArgumentException("depósitos no válidos: " + tanks);
        if (tier < 1 || tier > 3) throw new IllegalArgumentException("nivel de máquina no válido: " + tier);
        if (inputSlots < 1 || inputSlots > 6) throw new IllegalArgumentException("entradas no válidas: " + inputSlots);
        if (outputSlots < 1 || outputSlots > 6) throw new IllegalArgumentException("salidas no válidas: " + outputSlots);
    }

    /** Sin depósitos. */
    public MachineSpec(String id, int tier, int inputSlots, int outputSlots, boolean oneSlotPerIngredient) {
        this(id, tier, inputSlots, outputSlots, oneSlotPerIngredient, NO_TANKS);
    }

    /** Con las seis salidas, como en la 4A. */
    public MachineSpec(String id, int tier, int inputSlots, boolean oneSlotPerIngredient) {
        this(id, tier, inputSlots, 6, oneSlotPerIngredient);
    }
}
