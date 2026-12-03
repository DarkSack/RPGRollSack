package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.ItemHandler;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Un dispositivo colocado. Solo el hilo principal lo toca. */
public final class Device implements DeviceView {
    public final UUID id;
    public final DeviceType type;
    public final BlockPos pos;
    public final UUID owner;
    public String access;               // PRIVATE, TRUSTED o PUBLIC
    public DeviceState state;
    public final Map<String, String> data;
    public final DeviceInventory inventory;
    public long lastTick;
    public boolean dirty;
    public boolean busy;
    /** Aviso de cambio de estado, en el hilo principal; lo pone DeviceService al entrar en juego. */
    Runnable stateChanged = () -> { };

    public Device(UUID id, DeviceType type, BlockPos pos, UUID owner, String access, DeviceState state,
            Map<String, String> data, DeviceInventory inventory) {
        this.id = id;
        this.type = type;
        this.pos = pos;
        this.owner = owner;
        this.access = access;
        this.state = state;
        this.data = data;
        this.inventory = inventory;
        if (type != null && inventory != null) inventory.setFilter((slot, item) -> type.accepts(this, slot, item));
    }

    private static final Gson GSON = new Gson();
    private static final Type DATA = new TypeToken<Map<String, String>>() { }.getType();

    /** Fila completa, con el inventario siempre (colocar, forma de ítem). */
    public DeviceRow toRow() {
        return row(true);
    }

    /**
     * Fila para el volcado: sin inventario (null) si no cambió, así no se reserializa ni se reescribe. Quien la
     * toma limpia {@code inventory.changed()}; si el guardado falla, {@code DeviceService.save} lo restaura.
     */
    public DeviceRow toFlushRow() {
        return row(inventory.changed());
    }

    private DeviceRow row(boolean withInventory) {
        if (!withInventory) {
            return new DeviceRow(id, type.id(), pos, owner, access, state, GSON.toJson(data), false, null);
        }
        byte[][] snap = inventory.snapshot();
        Map<Integer, byte[]> inv = new HashMap<>();
        for (int i = 0; i < snap.length; i++) {
            if (snap[i] != null) {
                inv.put(i, snap[i]);
            }
        }
        return new DeviceRow(id, type.id(), pos, owner, access, state, GSON.toJson(data), false, inv);
    }

    public static Device fromRow(DeviceRow r, DeviceType type, Stacks stacks) {
        Map<String, String> data = r.dataJson() == null ? null : GSON.fromJson(r.dataJson(), DATA);
        DeviceInventory inv = new DeviceInventory(type.inventorySize(), stacks);
        byte[][] snap = new byte[type.inventorySize()][];
        r.inventory().forEach((slot, b) -> {
            if (slot < snap.length) {
                snap[slot] = b;
            }
        });
        inv.load(snap);
        return new Device(r.id(), type, r.pos(), r.owner(), r.access(), r.state(),
                data == null ? new HashMap<>() : data, inv);
    }

    @Override public UUID id() { return id; }
    @Override public DeviceType type() { return type; }
    @Override public UUID owner() { return owner; }
    @Override public Location location() { return new Location(Bukkit.getWorld(pos.world()), pos.x(), pos.y(), pos.z()); }
    @Override public DeviceState state() { return state; }
    @Override public void setState(DeviceState s) {
        boolean changed = state != s;
        state = s;
        dirty = true;
        if (changed) stateChanged.run();
    }
    @Override public String data(String key) { return data.get(key); }
    @Override public void data(String key, String value) {
        if (value == null) data.remove(key); else data.put(key, value);
        dirty = true;
    }
    @Override public ItemHandler items() { return inventory; }
    @Override public void markDirty() { dirty = true; }
}
