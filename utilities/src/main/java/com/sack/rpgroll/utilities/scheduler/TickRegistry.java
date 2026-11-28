package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.device.Device;

import java.util.UUID;

/** Alta y baja de dispositivos en el planificador (lo implementa UtilitiesScheduler, Tarea 10). Hilo principal. */
public interface TickRegistry {
    void register(Device d);

    void unregister(UUID id);
}
