package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.utilities.api.MachineSpec;

import java.util.List;

/** Las máquinas que añade esta expansión; lo que hacen está en machines.yml. */
final class MachineCatalog {
    private static final List<MachineSpec> ALL = List.of(
            new MachineSpec("furnace_electric", 1, 3, false),
            new MachineSpec("crusher", 2, 3, false),
            new MachineSpec("alloy_smelter", 2, 3, true), // una ranura por ingrediente: uno no llena el sitio de los demás
            new MachineSpec("compactor", 2, 3, false),
            new MachineSpec("press_industrial", 2, 3, false));

    private MachineCatalog() {
    }

    static List<MachineSpec> all() {
        return ALL;
    }
}
