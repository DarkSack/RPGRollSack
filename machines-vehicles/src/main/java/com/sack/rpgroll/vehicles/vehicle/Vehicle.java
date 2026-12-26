package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.store.VehicleRow;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;

/** Un vehículo, fuera o en forma de ítem. Vive siempre en memoria; sus entidades son el {@link VehicleBody}. Solo hilo principal. */
public final class Vehicle {
    public static final int LOOK = 1;

    public final UUID id;
    public final VehicleDef def;
    public UUID owner;
    /** null = en forma de ítem. */
    public String world;
    public double x, y, z;
    public float yaw;
    public long energy;
    public int options;
    public long lastUsed;
    private final Map<SlotType, String> modules = new EnumMap<>(SlotType.class);
    private final Catalog catalog;
    private final Stacks stacks;
    private DeviceInventory cargo;

    // Solo mientras está en marcha
    public VehicleBody body;
    public double speed, fall;
    /** Falso mientras está quieto, sin piloto y apoyado: no gasta nada. */
    public boolean awake = true;
    /** El taladro encendido: se apaga al bajar el piloto. */
    public boolean drill;
    /** El nitro empuja en este tick. */
    public boolean boost;
    public double progress;
    public Block target;
    /** Hasta ese tick no vuelve a intentarlo: la bodega estaba llena o la zona protegida. */
    public int retryAt;
    /** El aviso que ve el piloto: la cola de una clave {@code status.}. */
    public String status = "idle";
    /** Prueba de carga: conduce y pica solo. */
    public boolean auto;

    public Vehicle(UUID id, VehicleDef def, UUID owner, Catalog catalog, Stacks stacks) {
        this.id = id;
        this.def = def;
        this.owner = owner;
        this.catalog = catalog;
        this.stacks = stacks;
        modules.putAll(def.defaults());
        cargo = new DeviceInventory(room(), stacks);
    }

    public static Vehicle load(VehicleRow r, VehicleDef def, Catalog catalog, Stacks stacks) {
        Vehicle v = new Vehicle(r.id(), def, r.owner(), catalog, stacks);
        v.modules.clear();
        for (String s : r.modules().split(";")) {
            String[] kv = s.split("=", 2);
            SlotType slot = kv.length == 2 ? SlotType.of(kv[0]) : null;
            if (slot != null) v.modules.put(slot, kv[1]);
        }
        // Si un módulo ya no existe o cambió de tamaño, lo guardado sigue cabiendo.
        v.cargo = new DeviceInventory(Math.max(v.room(), r.cargo().length), stacks);
        v.cargo.load(r.cargo());
        v.world = r.world();
        v.x = r.x();
        v.y = r.y();
        v.z = r.z();
        v.yaw = r.yaw();
        v.energy = Math.clamp(r.energy(), 0, def.battery());
        v.options = r.options();
        v.lastUsed = r.lastUsed();
        return v;
    }

    public VehicleRow row() {
        StringJoiner m = new StringJoiner(";");
        modules.forEach((slot, id) -> m.add(slot.key() + "=" + id));
        return new VehicleRow(id, def.id(), owner, world, x, y, z, yaw, energy, m.toString(), options, cargo.snapshot(), lastUsed);
    }

    /** El módulo puesto, o null si no hay o si su archivo ya no está. */
    public ModuleDef module(SlotType slot) {
        String id = modules.get(slot);
        return id == null ? null : catalog.modules().get(id);
    }

    public double stat(SlotType slot, String key, double missing) {
        ModuleDef m = module(slot);
        return m == null ? missing : m.stat(key, missing);
    }

    public DeviceInventory cargo() { return cargo; }

    /** Pone un módulo (null lo quita) si lo que hay en la bodega sigue cabiendo. */
    public boolean install(SlotType slot, String module) {
        String before = modules.get(slot);
        if (module == null) modules.remove(slot); else modules.put(slot, module);
        DeviceInventory next = new DeviceInventory(room(), stacks);
        for (int i = 0; i < cargo.size(); i++) {
            ItemStack s = cargo.get(i);
            if (!stacks.empty(s) && next.insert(s, false) < s.getAmount()) {
                if (before == null) modules.remove(slot); else modules.put(slot, before);
                return false;
            }
        }
        cargo = next;
        return true;
    }

    /** Pilas que caben con los módulos puestos. */
    private int room() {
        return Math.min(Catalog.MAX_STORAGE, def.storage() + (int) stat(SlotType.STORAGE, "slots", 0));
    }

    public boolean option(int bit) { return (options & bit) != 0; }

    public int cargoUsed() {
        int n = 0;
        for (int i = 0; i < cargo.size(); i++) if (!stacks.empty(cargo.get(i))) n++;
        return n;
    }

    /** Hasta 20: un bloque por tick, lo más que se mueve sin saltarse una pared. */
    public double maxSpeed() { return Math.min(20, def.forward() * stat(SlotType.MOTION, "speed", 1) * boosted("speed")); }
    public double acceleration() { return def.acceleration() * stat(SlotType.MOTION, "acceleration", 1) * boosted("acceleration"); }
    private double boosted(String key) { return boost ? stat(SlotType.BOOST, key, 1) : 1; }
    public double turn() { return def.turn() * stat(SlotType.MOTION, "turn", 1); }
    public boolean turnsInPlace() { return stat(SlotType.MOTION, "in-place", 0) > 0; }
}
