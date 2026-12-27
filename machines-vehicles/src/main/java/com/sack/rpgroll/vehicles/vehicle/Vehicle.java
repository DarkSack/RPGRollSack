package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Stats;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.store.VehicleRow;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;

/** Un vehículo, fuera o en forma de ítem. Vive siempre en memoria; sus entidades son el {@link VehicleBody}. Solo hilo principal. */
public final class Vehicle {
    /** Opciones que se guardan: girar con la mirada, y las luces siempre encendidas o siempre apagadas (ninguna = solas). */
    public static final int LOOK = 1, LIGHTS_ON = 2, LIGHTS_OFF = 4;
    /** Por encima pica a la mitad; al llegar a 100 se para hasta bajar a {@link #COOLED}. */
    public static final double WARM = 80, COOLED = 60;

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
    private final Map<SlotType, ModuleDef> fitted = new EnumMap<>(SlotType.class);
    private Stats stats;

    // Solo mientras está en marcha
    public VehicleBody body;
    public double speed, fall;
    /** Falso mientras está quieto, sin piloto y apoyado: no gasta nada. */
    public boolean awake = true;
    /** El taladro encendido: se apaga al bajar el piloto. */
    public boolean drill;
    /** El nitro empuja en este tick. */
    public boolean boost;
    /** 0 a 100. */
    public double heat;
    public boolean overheated;
    public boolean lit, braking;
    /** Lo que avanzó desde la última antorcha. */
    public double sinceTorch;
    /** Lo que lleva trabajado del suelo: rellenar o compactar. */
    public double ground;
    /** Aún le queda un hueco por tapar delante: no avanza hasta acabarlo. */
    boolean behind;
    /** El bloque al que apunta el brazo y por qué cara; null = plegado. */
    public Block aim;
    public BlockFace aimFace;
    /** Los mandos del brazo ({@link Arms}): pulsaciones por atender, brazo a mano, y una palada en marcha. */
    boolean pressed, clicked, levers, bite, unload;
    int biteAt, armRest, noteUntil;
    double leverTurn, leverR, leverH;
    /** Lo que queda por cortar del árbol que está talando, y por dónde empezó. */
    final java.util.Deque<Block> tree = new java.util.ArrayDeque<>();
    Block trunk;
    /** Lo que hay en el cucharón. Está guardado en la bodega: un corte solo olvida que estaba aparte. */
    final java.util.List<ItemStack> load = new java.util.ArrayList<>();
    Vehicle unloadTo;
    public int scanAt;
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
        options = def.arm().in(0);
        refit();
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
        // Una herramienta que falta (la máquina cambió de ranuras) vuelve a ser la de serie: sin ella no se podría usar.
        def.defaults().forEach((slot, module) -> { if (slot.required()) v.modules.putIfAbsent(slot, module); });
        v.refit();
        // Si un módulo ya no existe o cambió de tamaño, lo guardado sigue cabiendo.
        v.cargo = new DeviceInventory(Math.max(v.room(), r.cargo().length), stacks);
        v.cargo.load(r.cargo());
        v.world = r.world();
        v.x = r.x();
        v.y = r.y();
        v.z = r.z();
        v.yaw = r.yaw();
        v.energy = Math.clamp(r.energy(), 0, v.battery());
        v.options = r.options();
        v.lastUsed = r.lastUsed();
        return v;
    }

    public VehicleRow row() {
        StringJoiner m = new StringJoiner(";");
        modules.forEach((slot, id) -> m.add(slot.key() + "=" + id));
        return new VehicleRow(id, def.id(), owner, world, x, y, z, yaw, energy, m.toString(), options, cargo.snapshot(), lastUsed);
    }

    /** Rehace lo que se calcula de los módulos puestos. */
    private void refit() {
        fitted.clear();
        modules.forEach((slot, id) -> {
            ModuleDef m = catalog.modules().get(id);
            if (m != null) fitted.put(slot, m);
        });
        stats = Stats.of(fitted.values());
    }

    /** El módulo puesto, o null si no hay o si su archivo ya no está. */
    public ModuleDef module(SlotType slot) { return fitted.get(slot); }

    /** Los módulos puestos. */
    public Collection<ModuleDef> fitted() { return fitted.values(); }

    public Stats stats() { return stats; }

    public double stat(SlotType slot, String key, double missing) {
        ModuleDef m = module(slot);
        return m == null ? missing : m.stat(key, missing);
    }

    /** La ranura de la herramienta que trabaja si el piloto mira hacia {@code look}: la de atrás, si hay dos y mira hacia atrás. */
    public SlotType working(float look) {
        if (levers || bite) return armSlot();
        boolean front = fitted.containsKey(SlotType.FRONT), rear = fitted.containsKey(SlotType.REAR);
        if (front && rear) return Math.abs(ArmMath.off(yaw, look)) > 90 ? SlotType.REAR : SlotType.FRONT;
        return front ? SlotType.FRONT : rear ? SlotType.REAR : null;
    }

    /** La ranura que lleva un brazo, o null. */
    public SlotType armSlot() {
        for (SlotType t : new SlotType[] {SlotType.FRONT, SlotType.REAR}) {
            ModuleDef m = module(t);
            if (m != null && m.work().type() == Work.Type.ARM && def.slots().containsKey(t)) return t;
        }
        return null;
    }

    public DeviceInventory cargo() { return cargo; }

    /** Pone un módulo (null lo quita) si lo que hay en la bodega sigue cabiendo. */
    public boolean install(SlotType slot, String module) {
        String before = modules.get(slot);
        put(slot, module);
        DeviceInventory next = new DeviceInventory(room(), stacks);
        for (int i = 0; i < cargo.size(); i++) {
            ItemStack s = cargo.get(i);
            if (!stacks.empty(s) && next.insert(s, false) < s.getAmount()) {
                put(slot, before);
                return false;
            }
        }
        cargo = next;
        energy = Math.min(energy, battery());
        return true;
    }

    private void put(SlotType slot, String module) {
        if (module == null) modules.remove(slot); else modules.put(slot, module);
        refit();
    }

    /** RE que caben con los módulos puestos. */
    public long battery() { return def.battery() + (long) stats.sum("battery"); }

    /** Lo que gasta conducir un tick. */
    public long driveEnergy() { return Math.round(def.driveEnergy() * stats.mul("drive-energy")); }

    /** Calor que pierde por segundo. */
    public double cooling() { return def.cooling() + stats.sum("cooling"); }

    /** Lo que alcanza el brazo desde su pie; 0 si no lleva. */
    public double armReach() {
        SlotType at = armSlot();
        if (at == null) return 0;
        Work w = module(at).work();
        SlotDef slot = def.slots().get(at);
        return (w.boom() + w.stick()) * slot.scale() + stats.sum("reach");
    }

    /** Pilas que caben con los módulos puestos. */
    private int room() {
        return Math.min(Catalog.MAX_STORAGE, def.storage() + (int) stats.sum("slots"));
    }

    public ArmMode armMode() { return ArmMode.of(options); }

    /** Si lleva una herramienta que no es un brazo: esa se enciende y se apaga. */
    public boolean switched() {
        for (SlotType t : new SlotType[] {SlotType.FRONT, SlotType.REAR}) {
            ModuleDef m = module(t);
            if (m != null && m.work().type() != Work.Type.ARM) return true;
        }
        return false;
    }

    public boolean option(int bit) { return (options & bit) != 0; }

    public int cargoUsed() {
        int n = 0;
        for (int i = 0; i < cargo.size(); i++) if (!stacks.empty(cargo.get(i))) n++;
        return n;
    }

    /** Hasta 20: un bloque por tick, lo más que se mueve sin saltarse una pared. */
    public double maxSpeed() {
        return Math.min(20, def.forward() * stats.mul("speed") * boosted("speed") * (drill || aim != null ? stats.mul("work-speed") : 1));
    }
    public double acceleration() { return def.acceleration() * stats.mul("acceleration") * boosted("acceleration"); }
    private double boosted(String key) { return boost ? stat(SlotType.BOOST, key, 1) : 1; }
    public double turn() { return def.turn() * stats.mul("turn"); }
    public boolean turnsInPlace() { return stats.has("in-place"); }
}
