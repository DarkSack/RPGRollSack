package com.sack.rpgroll.utilities.energy.charge;

import com.sack.rpgroll.utilities.api.ChargeableItems;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.storage.Database;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * {@link ChargeableItems} sobre {@code u_item_energy}: una caché que solo toca el hilo principal. Una reserva se lee
 * de la base la primera vez que se ve su UUID; lo que cambia queda sucio y {@link #flush} lo escribe en un lote por
 * el hilo de la base. Una reserva sin fila (batería nunca cargada) vale 0.
 * <p>
 * shortcut: la caché no suelta nada (un long por batería vista); poner un LRU si alguna vez pesa.
 */
public final class ItemEnergyRepository implements ChargeableItems {
    private final Database db;
    private final Executor main;
    /** Capacidad por id de ítem cargable ({@link #registerType}). */
    private final Map<String, Long> types = new HashMap<>();
    private final Map<UUID, Long> values = new HashMap<>();
    /** Capacidad de cada reserva, tomada del ítem al verlo: el UUID solo no dice qué ítem es. */
    private final Map<UUID, Long> caps = new HashMap<>();
    private final Map<UUID, CompletableFuture<Long>> loading = new HashMap<>();
    private final Set<UUID> dirty = new HashSet<>();

    public ItemEnergyRepository(Database db, Executor main) {
        this.db = db;
        this.main = main;
    }

    @Override
    public void registerType(String itemId, long capacity) {
        if (itemId == null || itemId.isBlank() || capacity <= 0) {
            throw new IllegalArgumentException("Ítem cargable inválido: " + itemId + " / " + capacity);
        }
        types.put(itemId, capacity);
    }

    @Override
    public Optional<UUID> idOf(ItemStack item) {
        Long cap = typeCapacity(item);
        if (cap == null) return Optional.empty();
        Optional<UUID> id;
        try {
            id = Optional.ofNullable(item.getPersistentDataContainer().get(PortableBattery.CHARGE_KEY,
                    PersistentDataType.STRING)).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        id.ifPresent(u -> {
            caps.put(u, cap);
            if (!values.containsKey(u)) stored(u);
        });
        return id;
    }

    @Override
    public long capacity(ItemStack item) {
        Long cap = typeCapacity(item);
        return cap == null ? 0 : cap;
    }

    /** La capacidad del tipo del ítem; null si no es un ítem cargable registrado. Lee solo el PDC. */
    private Long typeCapacity(ItemStack item) {
        if (item == null || item.getAmount() <= 0) return null;
        var pdc = item.getPersistentDataContainer();
        return pdc == null ? null : types.get(pdc.get(com.sack.rpgroll.utilities.registry.UtilitiesItems.ID_KEY, PersistentDataType.STRING));
    }

    @Override
    public CompletableFuture<Long> stored(UUID id) {
        Long v = values.get(id);
        if (v != null) return CompletableFuture.completedFuture(v);
        CompletableFuture<Long> pending = loading.get(id);
        if (pending != null) return pending;
        CompletableFuture<Long> out = new CompletableFuture<>();
        loading.put(id, out);
        db.submit(c -> read(c, id)).whenCompleteAsync((got, ex) -> {
            loading.remove(id);
            if (ex != null) {
                out.completeExceptionally(ex); // sin valor en caché: el siguiente uso lo vuelve a pedir
                return;
            }
            values.putIfAbsent(id, got);
            out.complete(values.get(id));
        }, main);
        return out;
    }

    @Override
    public long cachedStored(UUID id) {
        Long v = values.get(id);
        if (v == null) {
            stored(id);
            return 0;
        }
        return v;
    }

    @Override
    public long insert(UUID id, long amount, boolean simulate) {
        Long v = values.get(id);
        if (v == null) {
            stored(id); // nunca se da por vacía una reserva sin cargar: se sobrescribiría la de la base
            return 0;
        }
        long add = SafeMath.transfer(amount, SafeMath.sub(caps.getOrDefault(id, 0L), v), Long.MAX_VALUE);
        if (add > 0 && !simulate) {
            values.put(id, SafeMath.add(v, add));
            dirty.add(id);
        }
        return add;
    }

    @Override
    public long extract(UUID id, long amount, boolean simulate) {
        Long v = values.get(id);
        if (v == null) {
            stored(id);
            return 0;
        }
        long take = SafeMath.transfer(amount, v, Long.MAX_VALUE);
        if (take > 0 && !simulate) {
            values.put(id, SafeMath.sub(v, take));
            dirty.add(id);
        }
        return take;
    }

    /**
     * Hilo principal: toma lo sucio y lo escribe en una transacción por el hilo de la base. Se limpia ya, no al
     * confirmar: un cambio hecho mientras vuela sigue sucio. Si la escritura falla, vuelve a quedar sucio.
     */
    public CompletableFuture<Void> flush() {
        if (dirty.isEmpty()) return CompletableFuture.completedFuture(null);
        Map<UUID, Long> batch = new HashMap<>();
        dirty.forEach(id -> batch.put(id, values.get(id)));
        dirty.clear();
        long now = System.currentTimeMillis();
        CompletableFuture<Void> f = db.transaction(c -> {
            write(c, batch, now);
            return null;
        });
        f.whenCompleteAsync((v, ex) -> {
            if (ex != null) dirty.addAll(batch.keySet());
        }, main);
        return f;
    }

    /** Para las pruebas. */
    boolean dirty(UUID id) {
        return dirty.contains(id);
    }

    private static long read(Connection c, UUID id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT stored FROM u_item_energy WHERE id = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Math.max(0, rs.getLong(1)) : 0;
            }
        }
    }

    /** UPDATE y, si no había fila, INSERT: igual en SQLite y MySQL. */
    private static void write(Connection c, Map<UUID, Long> batch, long now) throws SQLException {
        try (PreparedStatement up = c.prepareStatement("UPDATE u_item_energy SET stored = ?, updated_at = ? WHERE id = ?");
                PreparedStatement in = c.prepareStatement(
                        "INSERT INTO u_item_energy(id, stored, updated_at) VALUES (?, ?, ?)")) {
            for (Map.Entry<UUID, Long> e : batch.entrySet()) {
                up.setLong(1, e.getValue());
                up.setLong(2, now);
                up.setString(3, e.getKey().toString());
                if (up.executeUpdate() == 0) {
                    in.setString(1, e.getKey().toString());
                    in.setLong(2, e.getValue());
                    in.setLong(3, now);
                    in.executeUpdate();
                }
            }
        }
    }
}
