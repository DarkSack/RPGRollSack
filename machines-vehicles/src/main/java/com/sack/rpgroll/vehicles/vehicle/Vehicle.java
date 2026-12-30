package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Part;
import com.sack.rpgroll.vehicles.def.SlotDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Stats;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.store.VehicleRow;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;

/** Un vehículo, fuera o en forma de ítem. Vive siempre en memoria; sus entidades son el {@link VehicleBody}. Solo hilo principal. */
public final class Vehicle {
    /** Opciones que se guardan: girar con la mirada, las luces siempre encendidas o siempre apagadas (ninguna = solas) y si la bomba vacía. El 8 y el 16 son del {@link ArmMode}. */
    public static final int LOOK = 1, LIGHTS_ON = 2, LIGHTS_OFF = 4, PUMP_OUT = 32;
    /** Quién sube de acompañante, y el color con el que se pintó más uno: en las mismas opciones. */
    private static final int RIDERS = 9, PAINT = 11, LINE = 16;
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
    /** La raya a medias y los bloques de pintura que quedan en la boquilla. */
    Painter.Stroke stroke;
    double dye;
    /** Cuánta carretera pisa, de 0 a 1, y lo que cambia por ella su velocidad y su gasto. */
    public double road, roadSpeed = 1, roadEnergy = 1;
    /** Lo que lleva el depósito, en mB; {@code fluid} null = vacío. */
    public String fluid;
    public long mB;
    /** Lo que sale de procesar, en su propio depósito y de la misma capacidad. */
    public String made;
    public long madeMb;
    /** Los cofres de los que toma y en los que deja quien atiende la planta; null = ninguno. */
    public BlockPos takeFrom, leaveIn;
    /** Lo que tiene encargado un minero; null = nada. */
    MineJob mine;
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
    /** Los bloques que llevan las horquillas o el gancho. */
    java.util.List<Boxes.Held> held = java.util.List.of();
    /** La máquina que cuelga del gancho, y de cuál cuelga esta. */
    public Vehicle hung, hungBy;
    /** Lo que va del bloque al que apunta a la punta del brazo, en altura. */
    double aimUp = .8;
    /** De dónde se descolgó la máquina que lleva, por si hay que devolverla. */
    org.bukkit.Location hungFrom;
    /** El cabrestante: de quién tira (él mismo, hacia {@code anchor}), y desde cuándo está atascado. */
    public Vehicle reeled, reeledBy;
    Block anchor;
    int reelStuck;
    /** Lo que está subida la plataforma. */
    public double raised;
    /** La herramienta que se encendió, y el cofre en el que ya se comprobó que puede volcar. */
    SlotType drillAt;
    /** Quién la encendió. */
    UUID operator;
    Block opened;
    /** Lo que coloca, elegido al empezar; el último sitio, y los que le faltan de un pilote. */
    ItemStack laying;
    Block laid;
    java.util.Deque<Block> pile;
    /** Donde otro no deja poner: no se le vuelve a preguntar hasta que se apague. */
    final Set<Block> refused = new java.util.HashSet<>();
    /** La cota de la niveladora, el suelo que deja (null = la de sus ruedas), o lo más alto que llena la manguera con esa pulsación. */
    Integer level;
    /** Lo que ocupa el charco de esa pulsación, para que no se corra mientras se llena: x y z mínimas y máximas. */
    int[] pool;
    /** Lo que se está procesando; un corte solo pierde el avance: los ingredientes se gastan al acabar. */
    Processor.Job job;
    /** Los cofres y las fuentes que ya se comprobó que quien la encendió puede tocar: sin nadie dentro solo usa esos. */
    final Set<Block> granted = new java.util.HashSet<>();
    /** Los cofres por los que reparte la clasificadora, cuándo los vuelve a buscar y por qué ranura iba. */
    java.util.List<Block> homes = java.util.List.of();
    int homesAt, sortAt;
    /** Lo que admite la mitad de entrada de una planta; lo pone el servicio, que conoce las recetas. */
    java.util.function.Predicate<ItemStack> feeds = s -> true;
    /** Remolque: a quién lleva, quién lo lleva, si va enganchado por la cola y lo que rodó desde el último tick. */
    public Vehicle tow, towedBy;
    boolean towFlip;
    double pulled;
    /** El minero que la lleva, o null. */
    Autopilot.Shift shift;
    /** Lo que sabe del terreno quien la lleva, o null si va por galerías. */
    Rover rover;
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
        options = def.arm().in(def.offroad() > 0 ? ViewMode.FULL.in(0) : 0); // un coche tiene cristales: se ve por ellos
        refit();
        cargo = new DeviceInventory(room(), stacks);
        gate();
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
        v.gate();
        v.world = r.world();
        v.x = r.x();
        v.y = r.y();
        v.z = r.z();
        v.yaw = r.yaw();
        v.energy = Math.clamp(r.energy(), 0, v.battery());
        v.options = r.options();
        v.lastUsed = r.lastUsed();
        v.fluid = r.fluid();
        v.mB = r.mB();
        v.made = r.made();
        v.madeMb = r.madeMb();
        v.takeFrom = VehicleRow.chest(r.chests(), 0, r.world());
        v.leaveIn = VehicleRow.chest(r.chests(), 1, r.world());
        v.mine = r.world() == null ? null : MineJob.of(r.mine());
        v.held = Boxes.held(v);
        return v;
    }

    public VehicleRow row() {
        StringJoiner m = new StringJoiner(";");
        modules.forEach((slot, id) -> m.add(slot.key() + "=" + id));
        return new VehicleRow(id, def.id(), owner, world, x, y, z, yaw, energy, m.toString(), options, cargo.snapshot(), fluid, mB, made, madeMb,
                VehicleRow.chests(takeFrom, leaveIn), mine == null ? null : mine.text(), lastUsed);
    }

    /** Por fuera, en una planta solo se mete lo que sirve y en su mitad de entrada; lo hecho lo pone ella en la otra. */
    private void gate() {
        cargo.setFilter((i, s) -> !plant() || i < inputs() && feeds.test(s));
    }

    /** Si procesa: su bodega es media de entrada y media de salida. */
    public boolean plant() {
        ModuleDef m = module(SlotType.FRONT);
        return m != null && m.work().type() == Work.Type.PROCESS;
    }

    /** Las ranuras de entrada: todas, salvo en una planta. */
    public int inputs() { return plant() ? (cargo.size() + 1) / 2 : cargo.size(); }

    /** Si lo que lleva delante sigue trabajando sin nadie dentro. */
    public boolean alone() {
        ModuleDef m = module(SlotType.FRONT);
        return m != null && m.work().type().alone();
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
        SlotType at = looked(look);
        // Volcando, bombeando, colocando o amasando, volver la vista no cambia de herramienta; y con otra en marcha, mirar atrás no vuelca
        return drill && drillAt != null && drillAt != at && (hauls(drillAt) || hauls(at)) && fitted.containsKey(drillAt) ? drillAt : at;
    }

    private boolean hauls(SlotType at) {
        Work.Type t = at == null || module(at) == null ? null : module(at).work().type();
        return t == Work.Type.DUMP || t == Work.Type.PUMP || t == Work.Type.HITCH || t == Work.Type.WINCH
                || t == Work.Type.PLACE || t == Work.Type.MIX || t == Work.Type.LINE || t != null && t.alone();
    }

    private SlotType looked(float look) {
        // El archivo de la máquina pudo perder la ranura con la herramienta puesta
        boolean front = fitted.containsKey(SlotType.FRONT) && def.slots().containsKey(SlotType.FRONT), rear = fitted.containsKey(SlotType.REAR) && def.slots().containsKey(SlotType.REAR);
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

    /** Lo que tiene encargado un minero, o null. */
    public MineJob mine() { return mine; }

    /** Si ahora mismo la lleva un minero. */
    public boolean manned() { return shift != null; }

    /** Pone un módulo (null lo quita) si lo que hay en la bodega sigue cabiendo. */
    public boolean install(SlotType slot, String module) {
        String before = modules.get(slot);
        int half = plant() ? inputs() : 0;
        put(slot, module);
        if (Math.max(mB, madeMb) > tank()) {
            put(slot, before);
            return false;
        }
        DeviceInventory next = new DeviceInventory(room(), stacks);
        for (int i = 0; i < cargo.size(); i++) {
            ItemStack s = cargo.get(i);
            boolean ready = half > 0 && i >= half && plant();
            if (!stacks.empty(s) && next.insert(s, false, j -> half == 0 || !plant() || ready == j >= (next.size() + 1) / 2) < s.getAmount()) {
                put(slot, before);
                return false;
            }
        }
        cargo = next;
        gate();
        job = null;
        energy = Math.min(energy, battery());
        return true;
    }

    private void put(SlotType slot, String module) {
        if (module == null) modules.remove(slot); else modules.put(slot, module);
        refit();
    }

    /** Cambia el depósito de entrada por el de lo hecho, para que la bomba vacíe ese. */
    void swapTanks() {
        String f = fluid;
        long n = mB;
        fluid = made;
        mB = madeMb;
        made = f;
        madeMb = n;
    }

    /** Lo que va hecho de lo que procesa, de 0 a 1, y qué es: el id de su receta, o null. */
    public double progress() { return Processor.progress(this); }
    public String making() { return job == null ? null : job.recipe().id(); }

    /** RE que caben con los módulos puestos. */
    public long battery() { return def.battery() + (long) stats.sum("battery"); }

    /** Lo que cabe en el depósito, en mB; 0 = no lleva. */
    public long tank() { return (long) stats.sum("tank"); }

    /** Si ese ítem de la bodega es un cofre levantado: no se saca con la mano ni por el muelle. */
    public static boolean lifted(ItemStack s) { return Boxes.lifted(s); }

    /** Lo que lleva levantado, o null: el primer bloque basta para decirlo. */
    public Material carrying() { return held.isEmpty() ? null : held.getFirst().type(); }

    public int lifting() { return held.size(); }

    /** Si lleva algo en las horquillas o en el gancho. */
    boolean loaded() { return !held.isEmpty() || hung != null; }

    /** Si el piloto va en una plataforma: desde ahí trabaja con las manos. */
    public boolean platform() {
        ModuleDef m = module(SlotType.FRONT);
        return m != null && m.work().type() == Work.Type.PLATFORM;
    }

    /** Si son horquillas: cogen por debajo; el gancho, por arriba. */
    public boolean forks() { return lifts() && head().load() == 0; }

    /** Lo que hace el cabezal del brazo, o null. */
    Work head() { return module(SlotType.TOOL) == null ? null : module(SlotType.TOOL).work(); }

    /** Si el cabezal vierte en vez de cavar. */
    public boolean pours() { return armSlot() != null && head() != null && head().pour(); }

    /** Si en vez de cavar levanta: horquillas o gancho. */
    public boolean lifts() {
        ModuleDef head = module(SlotType.TOOL);
        return head != null && head.work().lift() && armSlot() != null;
    }

    /** Lo que gasta conducir un tick. */
    public long driveEnergy() { return Math.round(def.driveEnergy() * stats.mul("drive-energy") * roadEnergy); }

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

    public ViewMode view() { return ViewMode.of(options); }

    /** Si lleva una herramienta que no es un brazo: esa se enciende y se apaga. */
    public boolean switched() { return !hints().isEmpty(); }

    /** Qué explicar al montar de sus herramientas sin brazo: {@code drive.hint_*}. */
    public Set<String> hints() {
        Set<String> out = new LinkedHashSet<>();
        for (SlotType t : new SlotType[] {SlotType.FRONT, SlotType.REAR}) {
            ModuleDef m = module(t);
            if (m == null || m.work().type() == Work.Type.ARM) continue;
            out.add(switch (m.work().type()) {
                case DUMP -> "dump";
                case PUMP -> "pump";
                case HITCH -> "hitch";
                case WINCH -> "winch";
                case PLATFORM -> "platform";
                case MIX -> "mix";
                case LINE -> "line";
                case PROCESS -> "process";
                case SORT -> "sort";
                case PLACE -> m.work().once() ? "pile" : "place";
                case DIG -> m.work().level() ? "level" : "tool";
                default -> "tool";
            });
        }
        return out;
    }

    /** A quién deja subir de acompañante. */
    public enum Riders { TRUSTED, ALL, NOBODY }

    public Riders riders() { return Riders.values()[Math.min(options >> RIDERS & 3, 2)]; }

    public void riders(Riders r) { options = options & ~(3 << RIDERS) | r.ordinal() << RIDERS; }

    /** El color de la carrocería; -1 si no se puede pintar. */
    public int color() {
        int dye = options >> PAINT & 31;
        return def.paint() < 0 || dye == 0 || dye > 16 ? def.paint() : org.bukkit.DyeColor.values()[dye - 1].getColor().asRGB();
    }

    /** Falso si ya es de ese color o no se puede pintar. */
    public boolean paint(org.bukkit.DyeColor dye) {
        int now = options & ~(31 << PAINT) | dye.ordinal() + 1 << PAINT;
        if (def.paint() < 0 || now == options) return false;
        options = now;
        return true;
    }

    /** La raya que pinta y su color; van juntos en seis: primero los tipos y luego el otro color. */
    public Marks.Line line() { return Marks.Line.values()[lineAt() % 3]; }
    public Marks.Paint linePaint() { return Marks.Paint.values()[lineAt() / 3]; }
    private int lineAt() { return Math.min(options >> LINE & 7, 5); }

    /** Cambia el tipo o el color, y deja el otro. */
    public void nextLine(boolean color) {
        int now = lineAt(), next = color ? (now + 3) % 6 : now / 3 * 3 + (now + 1) % 3;
        options = options & ~(7 << LINE) | next << LINE;
    }

    /** Si lleva puesta la máquina de pintar rayas. */
    public boolean paints() { return module(SlotType.REAR) != null && module(SlotType.REAR).work().type() == Work.Type.LINE; }

    /** Con ruedas, y no sobre vías: le importa lo que pisa. */
    public boolean wheeled() {
        return !def.rails() && module(SlotType.MOTION) != null && module(SlotType.MOTION).parts().stream().anyMatch(p -> p.spin() == Part.Spin.WHEEL);
    }

    public boolean option(int bit) { return (options & bit) != 0; }

    public int cargoUsed() {
        int n = 0;
        for (int i = 0; i < cargo.size(); i++) if (!stacks.empty(cargo.get(i))) n++;
        return n;
    }

    /** Hasta 20: un bloque por tick, lo más que se mueve sin saltarse una pared. */
    public double maxSpeed() {
        double base = def.offroad() > 0 ? def.offroad() * stats.mul("offroad") * (1 - road) + def.forward() * road : def.forward() * roadSpeed;
        return Math.min(20, base * stats.mul("speed") * boosted("speed") * (drill || aim != null || tow != null ? stats.mul("work-speed") : 1) * (raised > .1 ? .3 : 1));
    }
    public double acceleration() { return def.acceleration() * stats.mul("acceleration") * boosted("acceleration"); }
    private double boosted(String key) { return boost ? stat(SlotType.BOOST, key, 1) : 1; }
    public double turn() { return def.turn() * stats.mul("turn"); }
    public boolean turnsInPlace() { return stats.has("in-place"); }
}
