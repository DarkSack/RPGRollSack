package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.device.Device;

/** Un menú de un dispositivo: se cierra si se rompe, lo guarda al cerrarse y entra en el refresco de energía. */
public interface DeviceGui {
    Device device();

    /** Lo llama el refresco de 20 ticks: solo repinta la energía. */
    default void refreshEnergy() {
    }
}
