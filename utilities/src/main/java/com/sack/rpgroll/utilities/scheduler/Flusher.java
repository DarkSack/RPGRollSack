package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Volcado periódico de los dispositivos sucios. Solo hilo principal. */
public final class Flusher implements Runnable {
    private final ChunkIndex index;
    private final DeviceService devices;
    /**
     * Otro volcado que va en el mismo instante (la carga de los ítems): el búfer de una estación y la reserva del ítem
     * que carga se escriben juntos, así una caída entre dos volcados no crea energía.
     */
    private final Supplier<CompletableFuture<?>> also;

    public Flusher(ChunkIndex index, DeviceService devices) {
        this(index, devices, () -> CompletableFuture.completedFuture(null));
    }

    public Flusher(ChunkIndex index, DeviceService devices, Supplier<CompletableFuture<?>> also) {
        this.index = index;
        this.devices = devices;
        this.also = also;
    }

    @Override
    public void run() {
        flush();
    }

    /**
     * Instantánea de los sucios que no estén en rotura ({@code busy}) y un solo lote con lo pendiente de
     * {@code unsaved}. {@code dirty} se limpia en la instantánea; si la base falla, {@code save} lo vuelve a poner.
     * Sin sucios, solo reintenta lo pendiente. Justo después, en el mismo tick, va {@code also}.
     */
    public CompletableFuture<Void> flush() {
        CompletableFuture<Void> own = flushDevices();
        return CompletableFuture.allOf(own, also.get());
    }

    private CompletableFuture<Void> flushDevices() {
        devices.unlinkAll();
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
