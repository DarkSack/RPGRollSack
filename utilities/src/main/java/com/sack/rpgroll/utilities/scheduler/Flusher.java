package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Volcado periódico de los dispositivos sucios. Solo hilo principal. */
public final class Flusher implements Runnable {
    private final ChunkIndex index;
    private final DeviceService devices;

    public Flusher(ChunkIndex index, DeviceService devices) {
        this.index = index;
        this.devices = devices;
    }

    @Override
    public void run() {
        flush();
    }

    /**
     * Instantánea de los sucios que no estén en rotura ({@code busy}) y un solo lote con lo pendiente de
     * {@code unsaved}. {@code dirty} se limpia en la instantánea; si la base falla, {@code save} lo vuelve a poner.
     * Sin sucios, solo reintenta lo pendiente.
     */
    public CompletableFuture<Void> flush() {
        List<Device> dirty = index.all().stream().filter(d -> d.dirty && !d.busy).toList();
        if (dirty.isEmpty()) {
            return devices.flushUnsaved();
        }
        List<DeviceRow> rows = dirty.stream().map(Device::toFlushRow).toList();
        // Se limpia ahora, no al confirmar: un cambio hecho mientras el guardado vuela debe seguir sucio. Si el
        // guardado falla, DeviceService.save vuelve a ensuciar los vivos.
        dirty.forEach(d -> {
            d.dirty = false;
            d.inventory.setChanged(false);
        });
        return devices.save(rows);
    }
}
