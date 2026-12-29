package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.Mover;
import com.sack.rpgroll.vehicles.drive.Rails;
import com.sack.rpgroll.vehicles.drive.Roads;
import com.sack.rpgroll.vehicles.store.ChunkDug;
import com.sack.rpgroll.vehicles.store.DugLog;
import com.sack.rpgroll.vehicles.store.PutLog;
import com.sack.rpgroll.vehicles.store.VehicleRow;
import com.sack.rpgroll.vehicles.store.VehicleStore;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Input;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/** Todos los vehículos y la única tarea que los mueve. Solo hilo principal. */
public final class VehicleService {
    private static final NamespacedKey DUG = new NamespacedKey("rpgroll_vehicles", "dug"), PUT = new NamespacedKey("rpgroll_vehicles", "put");
    private static final int SAVE_EVERY = 100, PURGE_EVERY = 6000;
    /** Paper guarda cada chunk cada 5 minutos; con 20 sobra. */
    private static final long WORLD_SAVED = 20 * 60_000L;

    private final UtilitiesApi api;
    private final Logger log;
    private final Digger digger;
    private final Groundwork groundwork = new Groundwork(this);
    private final Layer layer;
    private final Lamps lamps = new Lamps();
    private final Extras extras = new Extras(this);
    private final Scanner scanner;
    private final Arms arms;
    private final Boxes boxes;
    private final Hauler hauler;
    private final Processor processor;
    private final Autopilot autopilot;
    private Attendant attendant;
    private final VehicleStore store;
    private final DugLog dugLog;
    private final PutLog putLog;
    private final int perVehicle, perServer;
    private final BiConsumer<Player, Vehicle> hud;
    private final Map<UUID, Vehicle> vehicles = new HashMap<>();
    /** Los de un vehículo cuyo archivo ya no está: no se tocan. */
    private final Map<UUID, VehicleRow> unknown = new HashMap<>();
    private final Set<ChunkKey> settled = new HashSet<>();
    private List<Vehicle> out = new ArrayList<>();
    private Roads roads;
    private Marks marks;
    private Painter painter;
    private int age, turn;
    private boolean urgent;

    // Para la prueba de carga
    private final long[] cost = new long[1200];
    private int costs;

    public VehicleService(UtilitiesApi api, Catalog catalog, VehicleStore.Loaded loaded, Set<Material> deny, int perVehicle, int perServer,
            BiConsumer<Player, Vehicle> hud, LangManager lang, Logger log) {
        this.api = api;
        this.log = log;
        this.perVehicle = perVehicle;
        this.perServer = perServer;
        this.hud = hud;
        this.dugLog = loaded.dug();
        this.putLog = loaded.puts();
        this.digger = new Digger(this, deny);
        this.layer = new Layer(this, api);
        this.scanner = new Scanner(lang);
        this.arms = new Arms(this, lang);
        this.boxes = new Boxes(this, arms);
        this.hauler = new Hauler(this, api);
        this.processor = new Processor(this, api);
        this.autopilot = new Autopilot(this, api, digger, lang);
        this.store = new VehicleStore(api.storage(), dugLog, putLog, this::snapshot);
        roads(Roads.read(null, s -> { }), 0);
        read(loaded.vehicles(), catalog);
    }

    private void read(List<VehicleRow> rows, Catalog catalog) {
        for (VehicleRow r : rows) {
            VehicleDef def = catalog.vehicles().get(r.type());
            if (def == null) {
                unknown.put(r.id(), r);
                log.warning("Vehículo " + r.id() + " de un tipo que ya no está: " + r.type());
                continue;
            }
            Vehicle v = Vehicle.load(r, def, catalog, Stacks.BUKKIT);
            v.feeds = s -> processor.feeds(v, s);
            vehicles.put(r.id(), v);
        }
        relist();
    }

    /** Vuelve a montar todos con lo que digan ahora los archivos. Quien fuera dentro se baja. */
    public void reload(Catalog catalog) {
        removeBodies();
        List<VehicleRow> rows = new ArrayList<>(unknown.values());
        for (Vehicle v : vehicles.values()) if (!v.auto) rows.add(v.row());
        vehicles.clear();
        unknown.clear();
        read(rows, catalog);
    }

    public void roads(Roads roads, int perChunk) {
        this.roads = roads;
        marks = new Marks(roads, perChunk);
        painter = new Painter(marks);
    }

    public Marks marks() { return marks; }

    public Digger digger() { return digger; }
    public Scanner scanner() { return scanner; }
    public Arms arms() { return arms; }
    Boxes boxes() { return boxes; }

    Hauler hauler() { return hauler; }
    Processor processor() { return processor; }
    /** Quien atiende las plantas sin ser un jugador. */
    public Attendant attendant(double reach, int load) { return attendant = new Attendant(this, api, reach, load); }
    /** El de antes; null sin RPGRoll-Workers. */
    Attendant attendant() { return attendant; }
    public Autopilot autopilot() { return autopilot; }
    public VehicleStore store() { return store; }
    public Collection<Vehicle> all() { return Collections.unmodifiableCollection(vehicles.values()); }
    public Vehicle byId(UUID id) { return vehicles.get(id); }
    public boolean known(UUID id) { return vehicles.containsKey(id) || unknown.containsKey(id); }

    private VehicleRow snapshot(UUID id) {
        Vehicle v = vehicles.get(id);
        return v == null || v.auto ? null : v.row();
    }

    boolean isDevice(Block b) {
        return api.deviceAt(b).isPresent();
    }

    private void relist() {
        out = new ArrayList<>(vehicles.values().stream().filter(v -> v.world != null).toList());
    }

    // --- Colocar y recoger ---

    /** Pone en el mundo uno nuevo o uno que estaba en forma de ítem, y lo guarda ya. */
    public void place(Vehicle v, World w, double x, double y, double z, float yaw) {
        vehicles.put(v.id, v);
        v.feeds = s -> processor.feeds(v, s);
        v.world = w.getName();
        v.x = x;
        v.y = y;
        v.z = z;
        v.yaw = yaw;
        v.speed = v.fall = 0;
        v.awake = true;
        v.lastUsed = System.currentTimeMillis();
        v.body = new VehicleBody(v, w);
        relist();
        save(v);
    }

    /** Suelta a quien remolque, cuelgue o arrastre, y se suelta de quien lo lleve. */
    private void release(Vehicle v) {
        Hauler.free(v);
        Boxes.drop(v);
        if (v.hungBy != null) Boxes.drop(v.hungBy);
        Hauler.slack(v);
        v.raised = 0;
    }

    /** Lo quita del mundo; con todo dentro, pasa a su ítem. */
    public void pickUp(Vehicle v) {
        autopilot.leave(v);
        release(v);
        v.drill = false;
        digger.stop(v);
        lamps.off(v);
        if (v.body != null) v.body.remove();
        v.body = null;
        v.world = null;
        v.takeFrom = v.leaveIn = null; // en otro sitio serán otros
        v.mine = null;
        v.rover = null;
        relist();
        save(v);
    }

    /** Borra uno de la prueba de carga: nunca estuvo en la base. */
    public void discard(Vehicle v) {
        if (!v.auto) throw new IllegalStateException("solo los de prueba");
        release(v);
        digger.stop(v);
        lamps.off(v);
        if (v.body != null) v.body.remove();
        vehicles.remove(v.id);
        relist();
    }

    /** Un bloque pasó de su bodega al mundo: se guarda enseguida, para que un corte no lo deje en los dos sitios. */
    void placed(Vehicle v) {
        changed(v);
        urgent = true;
    }

    public void changed(Vehicle v) {
        if (!v.auto) store.changed(v.id);
    }

    /** Guarda ya ese vehículo con todo lo pendiente. */
    public void save(Vehicle v) {
        changed(v);
        api.storage().flush();
    }

    /** El vehículo de esa entidad; null si no es de ninguno o el cuerpo es viejo. */
    public Vehicle of(org.bukkit.entity.Entity e) {
        String id = e == null ? null : e.getPersistentDataContainer().get(VehicleBody.TAG, PersistentDataType.STRING);
        Vehicle v = id == null ? null : vehicles.get(UUID.fromString(id));
        return v == null || v.body == null || !v.body.owns(e) ? null : v;
    }

    public Vehicle ridden(Player p) {
        return of(p.getVehicle());
    }

    /** El que conduce; null si no va en ninguno o va de acompañante. */
    public Vehicle driven(Player p) {
        Vehicle v = ridden(p);
        return v != null && v.body.pilot() == p ? v : null;
    }

    public void removeBodies() {
        for (Vehicle v : out) {
            autopilot.leave(v);
            digger.stop(v);
            lamps.off(v);
            Player pilot = v.body == null ? null : v.body.pilot();
            double high = v.def.seat() + v.raised;
            release(v);
            if (v.body != null) v.body.remove();
            v.body = null;
            if (pilot != null) stepOff(pilot, v, high);
        }
    }

    /** Deja a quien baja de lo alto en la azotea de al lado, si la hay, o al pie de la máquina. {@code high}: a qué altura iba. */
    public void stepOff(Player p, Vehicle v, double high) {
        World w = p.getWorld();
        if (high < 3 || !w.getName().equals(v.world)) return;
        for (double y : new double[] {v.y + high, v.y}) for (int turn : new int[] {0, 45, -45, 90, -90, 135, -135, 180}) {
            for (double far = v.def.width() / 2 + .8; far <= Math.max(v.def.width(), v.def.length()) / 2 + 2; far++) {
                double yaw = Math.toRadians(p.getYaw() + turn);
                Block b = w.getBlockAt((int) Math.floor(v.x - Math.sin(yaw) * far), (int) Math.floor(y) + 1, (int) Math.floor(v.z + Math.cos(yaw) * far));
                for (int i = 0; i < 4; i++, b = b.getRelative(0, -1, 0)) {
                    if (!b.isPassable() || b.isLiquid() || !b.getRelative(0, 1, 0).isPassable() || !b.getRelative(0, -1, 0).isSolid()) continue;
                    org.bukkit.Location to = b.getLocation().add(.5, 0, .5);
                    to.setRotation(p.getYaw(), p.getPitch());
                    p.setFallDistance(0);
                    p.teleport(to);
                    return;
                }
            }
        }
    }

    /** Al bajar de un coche, de pie junto a su puerta; si ahí no cabe, donde estaba. */
    public void beside(Player p, Vehicle v) {
        org.bukkit.Location was = p.getLocation();
        if (!was.getWorld().getName().equals(v.world) || Math.hypot(was.getX() - v.x, was.getZ() - v.z) > v.def.length()) return;
        double yaw = Math.toRadians(v.yaw), lx = Math.cos(yaw), lz = Math.sin(yaw), out = (was.getX() - v.x) * lx + (was.getZ() - v.z) * lz;
        double far = Math.copySign(v.def.width() / 2 + .5, out) - out;
        for (double up : new double[] {0, .5, 1, -.5, -1}) {
            org.bukkit.Location to = new org.bukkit.Location(was.getWorld(), was.getX() + lx * far, v.y + up, was.getZ() + lz * far, was.getYaw(), was.getPitch());
            var body = org.bukkit.util.BoundingBox.of(to.clone().add(0, .92, 0), .3, .9, .3);
            if (!to.isChunkLoaded() || was.getWorld().hasCollisionsIn(body) || !was.getWorld().hasCollisionsIn(body.clone().shift(0, -.6, 0))) continue;
            p.setFallDistance(0);
            p.teleport(to);
            return;
        }
    }

    // --- Cada tick ---

    public void tick() {
        long t = System.nanoTime();
        age++;
        int left = perServer;
        turn = out.isEmpty() ? 0 : (turn + 1) % out.size(); // quien empieza cambia: si no llega para todos, se reparte
        for (int i = 0; i < out.size(); i++) {
            Vehicle v = out.get((turn + i) % out.size());
            try {
                left -= tick(v, Math.min(left, perVehicle));
            } catch (RuntimeException e) { // el fallo de uno no para a los demás
                log.log(java.util.logging.Level.SEVERE, "Vehículo " + v.id, e);
                v.speed = 0;
                v.awake = false;
            }
        }
        scanner.tick();
        cost[costs++ % cost.length] = System.nanoTime() - t;
        if (age % SAVE_EVERY == 0 && store.pending() || urgent && age % 4 == 0) {
            urgent = false;
            api.storage().flush();
        }
        if (age % PURGE_EVERY == 0) {
            store.purge(System.currentTimeMillis(), WORLD_SAVED, Bukkit.getWorlds().stream().filter(World::isAutoSave).map(World::getName).toList())
                    .whenComplete((ok, e) -> { if (e != null) log.warning("No se pudo limpiar mv_dug: " + e.getMessage()); });
        }
    }

    private int tick(Vehicle v, int allowed) {
        int phase = age + (v.id.hashCode() & 0xff);
        if (v.body != null && !v.body.valid()) {
            autopilot.leave(v);
            v.body.remove(); // un /kill puede llevarse solo la raíz: el resto quedaría como un doble que no responde
            v.body = null;
            release(v);
        }
        if (v.body == null) {
            if (phase % 10 != 0) return 0;
            World w = Bukkit.getWorld(v.world);
            if (w == null || !w.isChunkLoaded((int) Math.floor(v.x) >> 4, (int) Math.floor(v.z) >> 4)) return 0;
            v.body = new VehicleBody(v, w);
        }
        World w = v.body.root().getWorld();
        if (v.shift != null) return mined(w, v, phase, allowed);
        Player pilot = v.auto ? Bukkit.getPlayer(v.owner) : v.body.pilot();
        v.body.veil(v.auto ? null : pilot, v.view());
        boolean alone = pilot == null && v.drill && v.alone(); // una planta sigue sin nadie dentro
        if (pilot == null) {
            v.drill = alone;
            arms.reset(v);
            if (v.reeled != null) Hauler.slack(v);
        }
        cool(w, v, phase);
        if (pilot == null && !v.awake) {
            if (phase % 20 == 0 && !Mover.supported(w, v)) v.awake = true; // le quitaron el suelo
            if (phase % 100 == 0) extras.sun(w, v, 100);
            return 0;
        }
        v.awake = true;
        Input in = pilot == null || v.auto ? null : pilot.getCurrentInput();
        int throttle = v.auto ? pilot == null ? 0 : 1 : in == null ? 0 : (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0);
        int steer = in == null ? 0 : (in.isRight() ? 1 : 0) - (in.isLeft() ? 1 : 0);
        SlotType tool = v.working(pilot == null || v.auto ? v.yaw : pilot.getYaw());
        Work work = tool == null ? null : v.module(tool).work();
        boolean arm = pilot != null && work != null && work.type() == Work.Type.ARM;
        boolean on = work != null && (alone || pilot != null && (arm ? arms.tick(w, v, pilot, in, phase) : v.auto || v.drill));
        if (!arm) {
            if (v.levers || v.bite) arms.reset(v); // le quitaron el brazo con las palancas en la mano
            v.aim = null;
        }
        // Las teclas mueven el brazo, lo lleva otro o no anda
        if (v.levers || v.towedBy != null || v.hungBy != null || v.reeled == v || v.def.fixed() || v.drill && v.pile != null) throttle = steer = 0;
        if (v.raised > 0 || work != null && work.type() == Work.Type.PLATFORM) on = hauler.raise(w, v, pilot, in, work, tool) && work != null;
        if (v.def.rails() && throttle != 0 && v.towedBy == null && Rails.under(w, v) == null) Arms.note(v, phase, "off_rails");
        if (throttle != 0 || v.speed != 0) roads.feel(w, v);
        long drive = v.driveEnergy();
        if (throttle != 0 && v.energy < drive || throttle > 0 && on && v.behind) throttle = 0;
        v.behind = false;
        long nitro = (long) v.stat(SlotType.BOOST, "drain", 0);
        boolean before = v.boost;
        v.boost = in != null && in.isSprint() && throttle > 0 && v.module(SlotType.BOOST) != null && v.energy >= drive + nitro;
        double ox = v.x, oy = v.y, oz = v.z;
        long energy = v.energy;
        float yaw = v.yaw;
        double was = Math.abs(v.speed);
        // Nivelando, el escalón se quita: no se sube
        double moved = v.hungBy != null || v.reeled == v || v.reeledBy != null ? 0 : Mover.drive(w, v, throttle, steer, v.option(Vehicle.LOOK) && in != null && !v.levers ? pilot.getYaw() : Float.NaN, on && work.fill() ? 0 : 1 + v.stats().sum("step"));
        if (v.tow != null && !hauler.pull(w, v)) { // el de atrás no cabe: no se mueve ninguno
            v.x = ox;
            v.y = oy;
            v.z = oz;
            v.yaw = yaw;
            v.speed = moved = 0;
            Arms.note(v, phase, "tow_stuck");
        }
        if (v.reeled != null) hauler.reel(w, v, pilot, phase);
        if (throttle != 0) v.energy -= drive;
        if (v.boost && moved > .02) { // contra una pared no gasta
            v.energy -= nitro;
            flames(w, v, !before);
        }
        v.braking = pilot != null && (v.speed < 0 || Math.abs(v.speed) < was - .02);
        lights(w, v, pilot != null, phase);
        int broken = 0;
        if (!on) Painter.lift(v);
        // Marcha atrás no pica por delante, ni levanta un muro contra el que iría a chocar
        if (!on || throttle < 0 && (work.type() == Work.Type.DIG && v.def.slots().get(tool).yaw() == 0 || work.type() == Work.Type.PLACE && !work.swap())) {
            digger.stop(v);
            if (phase >= v.noteUntil) v.status = v.energy < drive ? "no_energy" : on ? "on" : v.boost ? "boost" : Arms.idle(v);
        } else if (v.overheated) {
            digger.stop(v);
            v.status = "hot";
        } else {
            if (arm && !v.body.aimed()) {
                digger.stop(v);
                if (!v.pours() || phase >= v.noteUntil) v.status = v.aim == null ? "aim" : "on"; // con Espacio pulsado repite, y el aviso no se leería
            } else if (v.unload) {
                if (v.lifts()) boxes.put(w, v, pilot, phase);
                else arms.unload(w, v, pilot, phase);
            } else if (arm && v.lifts()) {
                boxes.lift(w, v, pilot, v.head(), phase);
            } else if (work.type() == Work.Type.DUMP) {
                hauler.dump(w, v, pilot, tool, phase);
            } else if (work.type() == Work.Type.PUMP) {
                hauler.pump(w, v, pilot, tool, phase);
            } else if (work.type() == Work.Type.PLACE) {
                broken = layer.lay(w, v, pilot, tool, phase, allowed);
            } else if (work.type().alone()) {
                Player who = pilot != null ? pilot : v.operator == null ? null : Bukkit.getPlayer(v.operator);
                if (work.type() == Work.Type.SORT) processor.sort(w, v, who, tool, phase);
                else processor.process(w, v, who, tool, phase);
            } else if (work.type() == Work.Type.LINE) {
                painter.paint(w, v, pilot, tool, phase, steer);
            } else if (work.type() == Work.Type.MIX) {
                layer.mix(w, v, tool, phase);
            } else if (arm && v.pours()) {
                broken = layer.pour(w, v, pilot, phase, allowed);
                arms.after(v, phase);
            } else if (work.level() && v.level != null && Math.floor(v.y + .55) < v.level) { // cayó por debajo de su cota: delante haría un muro
                v.drill = false;
                Arms.note(v, phase, "level_lost");
            } else if (work.type() == Work.Type.PLATFORM || work.type() == Work.Type.WINCH) {
                v.status = "raising";
            } else if (work.type() != Work.Type.CONVERT) {
                broken = digger.dig(w, v, pilot, tool, phase, allowed);
                if (arm) arms.after(v, phase);
            } else {
                v.status = "on";
            }
            if (v.status.equals("on") && (work.fill() || work.type() == Work.Type.CONVERT)) broken += groundwork.work(w, v, pilot, tool, phase, allowed - broken);
            if (arm && v.aim != null && !v.unload && !v.pours() && phase % 3 == 0) outline(w, v, pilot);
        }
        v.body.follow(Mover.slope(w, v));
        v.body.animate(moved + v.pulled, on && WORKING.contains(v.status), pilot != null);
        v.pulled = 0;
        if (v.hung != null) boxes.carry(w, v);
        if (pilot != null && !v.auto) extras.tick(w, v, pilot, phase, moved);
        else if (alone && phase % 20 == 0) extras.power(w, v);
        if (v.auto) {
            v.energy = v.battery();
            v.heat = 0;
            if (v.cargoUsed() >= v.cargo().size() - 2) for (int i = 0; i < v.cargo().size(); i++) v.cargo().extract(i, 99, false);
        }
        if (ox != v.x || oy != v.y || oz != v.z || yaw != v.yaw || energy != v.energy) {
            v.lastUsed = System.currentTimeMillis();
            changed(v);
        }
        if (pilot == null) {
            if (!alone && v.speed == 0 && v.fall == 0 && v.raised == 0 && v.hung == null && v.hungBy == null && v.reeled == null && v.reeledBy == null && v.body.settled()) v.awake = false;
        } else if (!v.auto) {
            if (phase % 4 == 0) hud.accept(pilot, v);
            if (Math.abs(moved) > .02 && phase % 7 == 0) {
                w.playSound(v.body.root().getLocation(), Sound.ENTITY_MINECART_RIDING, .35f, (float) Math.min(1.6, .7 + Math.abs(v.speed) / 8));
            }
        }
        return broken;
    }

    /** Un tick con un minero a los mandos. */
    private int mined(World w, Vehicle v, int phase, int allowed) {
        double ox = v.x, oy = v.y, oz = v.z;
        long energy = v.energy;
        float yaw = v.yaw;
        cool(w, v, phase);
        v.awake = true;
        v.body.veil(null, v.view());
        Player boss = Bukkit.getPlayer(v.shift.boss);
        int broken = autopilot.tick(w, v, phase, allowed);
        double moved = Math.hypot(v.x - ox, v.z - oz) * Math.signum(v.speed);
        v.braking = v.speed < 0;
        lights(w, v, v.shift != null, phase);
        v.body.follow(Mover.slope(w, v));
        v.body.animate(moved, v.drill && WORKING.contains(v.status), v.shift != null);
        if (phase % 20 == 0) extras.power(w, v);
        if (boss != null && v.stats().has("torches")) extras.torch(w, v, boss, moved);
        if (ox != v.x || oy != v.y || oz != v.z || yaw != v.yaw || energy != v.energy) {
            v.lastUsed = System.currentTimeMillis();
            changed(v);
        }
        if (Math.abs(moved) > .02 && phase % 7 == 0) w.playSound(v.body.root().getLocation(), Sound.ENTITY_MINECART_RIDING, .35f, .9f);
        return broken;
    }

    private static final Set<String> WORKING = Set.of("digging", "on", "filling", "compacting", "dumping", "pumping_in", "pumping_out", "raising", "winching", "laying", "pouring", "mixing", "processing", "sorting", "painting");

    /** Se enfría siempre, también aparcado. */
    private static void cool(World w, Vehicle v, int phase) {
        if (v.heat <= 0) return;
        if (v.heat >= 100) v.overheated = true;
        v.heat = Math.clamp(v.heat - v.cooling() / 20, 0, 100);
        if (v.heat <= Vehicle.COOLED) v.overheated = false;
        if (v.heat >= Vehicle.WARM && phase % 8 == 0) w.spawnParticle(Particle.SMOKE, v.x, v.y + v.def.height() * .8, v.z, 4, .3, .2, .3, .02);
    }

    /** Solas se encienden de noche y bajo tierra; el panel las deja fijas. Sin nadie dentro, apagadas. */
    private void lights(World w, Vehicle v, boolean manned, int phase) {
        double drain = 0;
        boolean any = false;
        for (ModuleDef m : v.fitted()) {
            if (m.stat("light", 0) <= 0) continue;
            any = true;
            drain += m.stat("drain", 0);
        }
        boolean on = v.lit;
        if (!manned || !any || v.option(Vehicle.LIGHTS_OFF) || v.energy < drain) on = false;
        else if (v.option(Vehicle.LIGHTS_ON)) on = true;
        else if (phase % 10 == 0) {
            Block b = w.getBlockAt((int) Math.floor(v.x), Math.clamp((int) Math.floor(v.y + v.def.height() + .5), w.getMinHeight(), w.getMaxHeight() - 1), (int) Math.floor(v.z));
            on = b.getLightFromSky() < 8 || !w.isDayTime();
        }
        if (on) v.energy -= (long) drain;
        if (on != v.lit) w.playSound(v.body.root().getLocation(), Sound.BLOCK_LEVER_CLICK, .4f, 1.6f);
        v.lit = on;
        if (!on) lamps.off(v);
        else if (phase % 2 == 0) lamps.update(w, v, phase % 20 == 0);
    }

    /** Las esquinas de lo que va a sacar el cucharón, solo para el piloto. */
    private static void outline(World w, Vehicle v, Player pilot) {
        ModuleDef head = v.module(SlotType.TOOL);
        List<Block> cells = head == null ? List.of() : Digger.volume(w, v, head.work());
        if (cells.isEmpty()) return;
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (Block b : cells) {
            x0 = Math.min(x0, b.getX());
            y0 = Math.min(y0, b.getY());
            z0 = Math.min(z0, b.getZ());
            x1 = Math.max(x1, b.getX() + 1);
            y1 = Math.max(y1, b.getY() + 1);
            z1 = Math.max(z1, b.getZ() + 1);
        }
        for (int i = 0; i < 8; i++) {
            pilot.spawnParticle(Particle.DUST, (i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1, 1, 0, 0, 0, 0, MARK);
        }
    }

    private static final Particle.DustOptions MARK = new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 200, 40), .9f);

    /** Enciende o apaga la herramienta; el enganche, en cambio, engancha o suelta. */
    public void toggleDrill(Vehicle v, Player p) {
        SlotType at = v.working(v.body.pilot() == p ? p.getYaw() : v.yaw);
        if (at != null && v.module(at).work().type() == Work.Type.HITCH) {
            hauler.hitch(v.body.root().getWorld(), v, p, at, age + (v.id.hashCode() & 0xff));
            return;
        }
        if (at != null && v.module(at).work().type() == Work.Type.PLATFORM) return; // esa se mantiene pulsada
        if (at != null && v.module(at).work().type() == Work.Type.WINCH) {
            hauler.winch(v.body.root().getWorld(), v, p, at, age + (v.id.hashCode() & 0xff));
            return;
        }
        power(v, at, !v.drill, p.getUniqueId());
    }

    /** La enciende quien la atiende por {@code boss}. */
    void start(Vehicle v, UUID boss) { power(v, SlotType.FRONT, true, boss); }

    private void power(Vehicle v, SlotType at, boolean on, UUID by) {
        v.drill = on;
        v.drillAt = at;
        v.opened = v.laid = null;
        v.laying = null;
        v.pile = null;
        v.refused.clear();
        v.granted.clear();
        v.operator = by;
        v.homesAt = 0;
        v.awake = true; // una planta se enciende también desde fuera
        v.level = v.drill ? (int) Math.floor(v.y + .55) : null;
        v.body.root().getWorld().playSound(v.body.root().getLocation(), Sound.BLOCK_LEVER_CLICK, .7f, v.drill ? 1.2f : .8f);
    }

    /** El escape del nitro, por detrás. */
    private static void flames(World w, Vehicle v, boolean start) {
        double rad = Math.toRadians(v.yaw), back = v.def.length() / 2 + .1, side = v.def.width() * .38;
        for (int s = -1; s <= 1; s += 2) {
            w.spawnParticle(Particle.FLAME, v.x + Math.sin(rad) * back + Math.cos(rad) * side * s, v.y + .9, v.z - Math.cos(rad) * back + Math.sin(rad) * side * s, 2, .05, .05, .05, .02);
        }
        if (start) w.playSound(v.body.root().getLocation(), Sound.ENTITY_BLAZE_SHOOT, .7f, .7f);
    }

    /** Media y percentil 99 de esta tarea desde la última lectura (como mucho, un minuto), en ms. */
    public double[] cost() {
        long[] c = java.util.Arrays.copyOf(cost, Math.min(costs, cost.length));
        costs = 0;
        java.util.Arrays.sort(c);
        return c.length == 0 ? new double[2] : new double[] {java.util.Arrays.stream(c).average().orElse(0) / 1e6, c[(int) (c.length * .99)] / 1e6};
    }

    // --- Lo picado ---

    void dug(Vehicle v, Block b, String material, List<byte[]> items) {
        if (v.auto) return;
        ChunkDug now = dugLog.dug(v.id, b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), material, items);
        b.getChunk().getPersistentDataContainer().set(DUG, PersistentDataType.BYTE_ARRAY, now.encode());
        store.changed(v.id);
    }

    /** Las horquillas levantaron un cofre: sus datos van con la bodega, como lo picado. */
    void lifted(Vehicle v, Block b, String material, byte[] item) {
        dug(v, b, material, List.of(item));
        putLog.lifted(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        placed(v);
    }

    /** Lo posaron: hasta que el mundo lo guarde, la base también lo tiene. */
    void put(Vehicle v, Block b, byte[] item) {
        var data = b.getChunk().getPersistentDataContainer();
        data.set(PUT, PersistentDataType.LONG_ARRAY, putLog.put(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), item, data.getOrDefault(PUT, PersistentDataType.LONG_ARRAY, new long[0])));
        placed(v);
    }

    /** Si el chunk recién cargado tiene algo que cuadrar. */
    public boolean unsettled(Chunk c) {
        return c.getPersistentDataContainer().has(DUG) || c.getPersistentDataContainer().has(PUT) || dugLog.waiting(key(c)) || putLog.waiting(key(c));
    }

    public void unload(Chunk c) {
        if (settled.remove(key(c))) dugLog.unload(key(c));
    }

    /** Cuadra el mundo y las bodegas en ese chunk, una vez por carga. */
    public void settle(Chunk c) {
        ChunkKey k = key(c);
        if (!settled.add(k)) return;
        boolean before = dugLog.waiting(k) || putLog.waiting(k);
        DugLog.Fix fix = dugLog.load(k, ChunkDug.decode(c.getPersistentDataContainer().get(DUG, PersistentDataType.BYTE_ARRAY)));
        for (DugLog.Row r : fix.clear()) {
            Block b = c.getWorld().getBlockAt(r.x(), r.y(), r.z());
            if (b.getType().name().equals(r.material())) digger.clear(b);
        }
        for (ChunkDug.Entry e : fix.credit()) {
            Vehicle v = vehicles.get(e.vehicle());
            for (byte[] bytes : e.items()) {
                ItemStack s = ItemStack.deserializeBytes(bytes);
                int in = v == null ? 0 : v.cargo().insert(s, false);
                if (in < s.getAmount()) c.getWorld().dropItem(new org.bukkit.Location(c.getWorld(), e.x() + .5, e.y() + .5, e.z() + .5), s.asQuantity(s.getAmount() - in));
            }
            if (v == null) continue;
            Boxes.refresh(v);
            changed(v);
        }
        if (!fix.clear().isEmpty() || !fix.credit().isEmpty()) {
            log.info("Chunk " + k + ": " + fix.clear().size() + " bloques ya picados y " + fix.credit().size() + " minerales devueltos tras el corte.");
        }
        ChunkDug now = dugLog.current(k);
        if (now.equals(ChunkDug.NONE)) c.getPersistentDataContainer().remove(DUG);
        else c.getPersistentDataContainer().set(DUG, PersistentDataType.BYTE_ARRAY, now.encode());
        long[] marks = c.getPersistentDataContainer().getOrDefault(PUT, PersistentDataType.LONG_ARRAY, new long[0]);
        List<PutLog.Put> boxesBack = putLog.load(k, marks);
        for (PutLog.Put p : boxesBack) Boxes.restore(c.getWorld().getBlockAt(p.x(), p.y(), p.z()), ItemStack.deserializeBytes(p.item()));
        if (!boxesBack.isEmpty()) log.info("Chunk " + k + ": " + boxesBack.size() + " cofres posados que el mundo no guardó, en su sitio.");
        marks = putLog.marks(k, marks, boxesBack);
        if (marks.length == 0) c.getPersistentDataContainer().remove(PUT);
        else c.getPersistentDataContainer().set(PUT, PersistentDataType.LONG_ARRAY, marks);
        if (before) store.settled(k, System.currentTimeMillis());
    }

    private static ChunkKey key(Chunk c) {
        return new ChunkKey(c.getWorld().getName(), c.getX(), c.getZ());
    }
}
