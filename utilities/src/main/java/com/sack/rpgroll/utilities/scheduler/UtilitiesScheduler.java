package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;

/**
 * Único planificador de dispositivos: una sola tarea de Bukkit cada tick, nada por dispositivo. Recorre la cola en
 * round robin con presupuesto de tiempo y de operaciones, y se degrada si el servidor va justo. Solo hilo principal.
 */
public final class UtilitiesScheduler implements Runnable, TickRegistry {
    /** Ticks seguidos por debajo del umbral antes de volver a un nivel más bajo. */
    static final int CALM_TICKS = 100;

    public record Stats(int active, int sleeping, long lastTickNanos, long ticksOverBudget) {
    }

    private final LongSupplier nanoTime;
    private final LongSupplier gameTime;
    private final DoubleSupplier mspt;
    private long budgetNanos;
    private int maxOpsPerTick;
    private final AuditLog audit;
    private DegradeLevel.Thresholds thresholds;

    // shortcut: cola en lista, baja O(n); pasar a lista enlazada si hay decenas de miles de dispositivos.
    private final List<Device> queue = new ArrayList<>();
    private final Map<UUID, Device> registered = new HashMap<>();
    private final Set<UUID> sleeping = new HashSet<>();
    private int cursor;
    private boolean running;

    private DegradeLevel level = DegradeLevel.NORMAL;
    private int calm;
    private long lastTickNanos;
    private long overBudget;

    public UtilitiesScheduler(LongSupplier nanoTime, LongSupplier gameTime, DoubleSupplier mspt, long budgetNanos,
            int maxOpsPerTick, AuditLog audit, DegradeLevel.Thresholds thresholds) {
        this.nanoTime = nanoTime;
        this.gameTime = gameTime;
        this.mspt = mspt;
        this.budgetNanos = budgetNanos;
        this.maxOpsPerTick = maxOpsPerTick;
        this.audit = audit;
        this.thresholds = thresholds;
    }

    /**
     * Idempotente por id. No entran los tipos con {@code tickInterval() <= 0} (no se tickean) ni los dispositivos en
     * PAUSED o ERROR: la pausa de un admin y el ERROR de un tick sobreviven así a recargar el chunk.
     */
    @Override
    public void register(Device d) {
        if (d.type.tickInterval() <= 0 || d.state == DeviceState.PAUSED || d.state == DeviceState.ERROR
                || registered.putIfAbsent(d.id, d) != null) {
            return;
        }
        d.lastTick = gameTime.getAsLong();
        queue.add(d);
    }

    @Override
    public void unregister(UUID id) {
        if (registered.remove(id) == null) {
            return;
        }
        sleeping.remove(id);
        if (!running) { // dentro de run() la cola se compacta al final
            compact();
        }
    }

    /** No se tickea hasta {@link #wake}. */
    public void sleep(UUID id) {
        if (registered.containsKey(id)) {
            sleeping.add(id);
        }
    }

    public void wake(UUID id) {
        sleeping.remove(id);
    }

    /** Hilo principal: aplica un performance.yml recargado. */
    public void reconfigure(long budgetNanos, int maxOpsPerTick, DegradeLevel.Thresholds thresholds) {
        this.budgetNanos = budgetNanos;
        this.maxOpsPerTick = maxOpsPerTick;
        this.thresholds = thresholds;
    }

    public DegradeLevel level() {
        return level;
    }

    public Stats stats() {
        return new Stats(registered.size() - sleeping.size(), sleeping.size(), lastTickNanos, overBudget);
    }

    private void compact() {
        int before = cursor;
        int removedBefore = 0;
        for (int i = 0; i < queue.size(); i++) {
            if (registered.get(queue.get(i).id) != queue.get(i) && i < before) {
                removedBefore++;
            }
        }
        queue.removeIf(d -> registered.get(d.id) != d);
        cursor = queue.isEmpty() ? 0 : (before - removedBefore) % queue.size();
    }

    private void updateLevel() {
        DegradeLevel target = thresholds.levelFor(mspt.getAsDouble());
        if (target.ordinal() >= level.ordinal()) {
            level = target;
            calm = 0;
        } else if (++calm >= CALM_TICKS) {
            level = target;
            calm = 0;
        }
    }

    @Override
    public void run() {
        long start = nanoTime.getAsLong();
        updateLevel();
        running = true;
        try {
            int n = queue.size();
            int ops = 0;
            int first = cursor;
            boolean stopped = false;
            long now = gameTime.getAsLong(); // el tiempo de juego no avanza dentro de un tick
            for (int k = 0; k < n && !queue.isEmpty(); k++) {
                int idx = (first + k) % n; // n fijo: lo registrado durante el recorrido va al final y espera al próximo tick
                Device d = queue.get(idx);
                if (registered.get(d.id) != d || sleeping.contains(d.id)) {
                    continue;
                }
                long interval = (long) d.type.tickInterval() * (level == DegradeLevel.SLOW ? 2 : 1);
                if (level == DegradeLevel.PAUSE && !d.type.essential() || now - d.lastTick < interval) {
                    continue;
                }
                if (ops >= maxOpsPerTick || nanoTime.getAsLong() - start >= budgetNanos) {
                    cursor = idx; // el siguiente tick sigue por aquí
                    stopped = true;
                    overBudget++;
                    break;
                }
                ops++;
                long elapsed = now - d.lastTick;
                d.lastTick = now;
                try {
                    d.type.tick(d, elapsed);
                } catch (Throwable t) {
                    fail(d, t);
                }
            }
            if (!stopped && !queue.isEmpty()) {
                cursor = first % queue.size();
            }
        } finally {
            running = false;
            compact();
            lastTickNanos = nanoTime.getAsLong() - start;
        }
    }

    /** Un tick que lanza deja el dispositivo en ERROR (en memoria, sucio) y fuera de la cola; se audita una vez. */
    private void fail(Device d, Throwable t) {
        registered.remove(d.id);
        sleeping.remove(d.id);
        try {
            d.setState(DeviceState.ERROR);
            audit.record("-", "device.tick.error", d.id.toString(), t.getClass().getName() + ": " + t.getMessage());
        } catch (Throwable ignored) {
            // nunca romper el bucle
        }
    }
}
