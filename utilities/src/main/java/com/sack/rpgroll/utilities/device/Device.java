package com.sack.rpgroll.utilities.device;

import java.util.ArrayList;
import com.sack.rpgroll.utilities.api.FluidHandler;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import java.util.Collection;
import java.util.List;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.store.ChestType;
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
    public final FluidTanks fluids;
    public final Bins bins;
    public long lastTick;
    public boolean dirty;
    public boolean busy;
    /** Lo recogido del mundo que aún no está en la base. */
    private final List<UUID> absorbed = new ArrayList<>();
    /** Si es de una sola pieza o cómo está montada; lo pone {@code Multiblocks} y no se guarda. */
    public enum Standing { SINGLE, WAITING, INCOMPLETE, WHOLE }
    public Standing standing = Standing.SINGLE;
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
        this.fluids = new FluidTanks(type == null ? List.of() : type.tanks(),
                (tank, fluid) -> type.acceptsFluid(this, tank, fluid));
        this.bins = new Bins(type == null ? List.of() : type.bins(), inventory == null ? Stacks.BUKKIT : inventory.stacks());
    }

    private static final Gson GSON = new Gson();
    private static final Type DATA = new TypeToken<Map<String, String>>() { }.getType();

    /** Fila completa, con todo su contenido siempre (colocar, forma de ítem). */
    public DeviceRow toRow() {
        return row(true, true, true);
    }

    /**
     * Fila para el volcado: sin inventario, fluidos o cantidades (null) si no cambiaron, así no se reserializan ni se
     * reescriben. Quien la toma llama a {@link #clearChanged}; si el guardado falla,
     * {@code DeviceService.save} los restaura.
     */
    public DeviceRow toFlushRow() {
        return row(inventory.changed(), fluids.changed(), bins.changed());
    }

    /** Esas entidades ya están dentro: el próximo guardado las apunta con el contenido. */
    public void absorbed(Collection<UUID> entities) {
        if (absorbed.addAll(entities)) dirty = true;
    }

    /** Si recogió algo que aún no está en la base. */
    boolean absorbing() {
        return !absorbed.isEmpty();
    }

    /** Si hay algo sin volcar: datos, inventario, fluidos o cantidades. */
    public boolean unsaved() {
        return dirty || inventory.changed() || fluids.changed() || bins.changed();
    }

    /** Lo hace quien toma una fila de volcado: ya va camino de la base. */
    public void clearChanged() {
        dirty = false;
        inventory.setChanged(false);
        fluids.setChanged(false);
        bins.setChanged(false);
        absorbed.clear();
    }

    private DeviceRow row(boolean withInventory, boolean withFluids, boolean withBins) {
        Map<Integer, byte[]> inv = null;
        if (withInventory) {
            byte[][] snap = inventory.snapshot();
            inv = new HashMap<>();
            for (int i = 0; i < snap.length; i++) {
                if (snap[i] != null) {
                    inv.put(i, snap[i]);
                }
            }
        }
        return new DeviceRow(id, type.id(), pos, owner, access, state, GSON.toJson(data), false, inv,
                withFluids ? fluids.snapshot() : null, withBins ? bins.snapshot() : null, List.copyOf(absorbed));
    }

    public static Device fromRow(DeviceRow r, DeviceType type, Stacks stacks) {
        Map<String, String> data = r.dataJson() == null ? null : GSON.fromJson(r.dataJson(), DATA);
        int size = type.inventorySize();
        if (type instanceof ChestType) { // con menos huecos en su archivo, lo que hay en los que sobran sigue ahí
            for (int slot : r.inventory().keySet()) size = Math.max(size, slot + 1);
        }
        DeviceInventory inv = new DeviceInventory(size, stacks);
        byte[][] snap = new byte[size][];
        r.inventory().forEach((slot, b) -> {
            if (slot < snap.length) {
                snap[slot] = b;
            }
        });
        inv.load(snap);
        Device d = new Device(r.id(), type, r.pos(), r.owner(), r.access(), r.state(),
                data == null ? new HashMap<>() : data, inv);
        if (r.fluids() != null) d.fluids.load(r.fluids());
        if (r.bins() != null) d.bins.load(r.bins());
        return d;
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
    /** Si puede trabajar y tratar con sus vecinas: a una de varios bloques no le falta nada. */
    public boolean usable() {
        return standing == Standing.SINGLE || standing == Standing.WHOLE;
    }

    /** Cambió algo que se ve aparte del estado. */
    public void redraw() { stateChanged.run(); }
    @Override public String data(String key) { return data.get(key); }
    @Override public void data(String key, String value) {
        if (value == null) data.remove(key); else data.put(key, value);
        dirty = true;
    }
    @Override public ItemHandler items() { return inventory; }
    @Override public FluidHandler fluids() { return fluids; }
    @Override public void markDirty() { dirty = true; }
}
