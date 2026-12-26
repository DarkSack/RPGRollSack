package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.drive.Mover;
import com.sack.rpgroll.vehicles.store.ChunkDug;
import com.sack.rpgroll.vehicles.store.DugLog;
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
    private static final NamespacedKey DUG = new NamespacedKey("rpgroll_vehicles", "dug");
    private static final int SAVE_EVERY = 100, PURGE_EVERY = 6000;
    /** Paper guarda cada chunk cada 5 minutos; con 20 sobra. */
    private static final long WORLD_SAVED = 20 * 60_000L;

    private final UtilitiesApi api;
    private final Logger log;
    private final Digger digger;
    private final VehicleStore store;
    private final DugLog dugLog;
    private final int perVehicle, perServer;
    private final BiConsumer<Player, Vehicle> hud;
    private final Map<UUID, Vehicle> vehicles = new HashMap<>();
    /** Los de un vehículo cuyo archivo ya no está: no se tocan. */
    private final Map<UUID, VehicleRow> unknown = new HashMap<>();
    private final Set<ChunkKey> settled = new HashSet<>();
    private List<Vehicle> out = new ArrayList<>();
    private int age, turn;

    // Para la prueba de carga
    private final long[] cost = new long[1200];
    private int costs;

    public VehicleService(UtilitiesApi api, Catalog catalog, VehicleStore.Loaded loaded, Set<Material> deny, int perVehicle, int perServer,
            BiConsumer<Player, Vehicle> hud, Logger log) {
        this.api = api;
        this.log = log;
        this.perVehicle = perVehicle;
        this.perServer = perServer;
        this.hud = hud;
        this.dugLog = loaded.dug();
        this.digger = new Digger(this, deny);
        this.store = new VehicleStore(api.storage(), dugLog, this::snapshot);
        for (VehicleRow r : loaded.vehicles()) {
            VehicleDef def = catalog.vehicles().get(r.type());
            if (def == null) {
                unknown.put(r.id(), r);
                log.warning("Vehículo " + r.id() + " de un tipo que ya no está: " + r.type());
                continue;
            }
            vehicles.put(r.id(), Vehicle.load(r, def, catalog, Stacks.BUKKIT));
        }
        relist();
    }

    public Digger digger() { return digger; }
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

    /** Lo quita del mundo; con todo dentro, pasa a su ítem. */
    public void pickUp(Vehicle v) {
        digger.stop(v);
        if (v.body != null) v.body.remove();
        v.body = null;
        v.world = null;
        relist();
        save(v);
    }

    /** Borra uno de la prueba de carga: nunca estuvo en la base. */
    public void discard(Vehicle v) {
        if (!v.auto) throw new IllegalStateException("solo los de prueba");
        digger.stop(v);
        if (v.body != null) v.body.remove();
        vehicles.remove(v.id);
        relist();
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
        return v == null || v.body == null || !(e.equals(v.body.root()) || v.body.root().equals(e.getVehicle())) ? null : v;
    }

    public Vehicle ridden(Player p) {
        return of(p.getVehicle());
    }

    public void removeBodies() {
        for (Vehicle v : out) {
            digger.stop(v);
            if (v.body != null) v.body.remove();
            v.body = null;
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
        cost[costs++ % cost.length] = System.nanoTime() - t;
        if (age % SAVE_EVERY == 0 && store.pending()) api.storage().flush();
        if (age % PURGE_EVERY == 0) {
            store.purge(System.currentTimeMillis(), WORLD_SAVED, Bukkit.getWorlds().stream().filter(World::isAutoSave).map(World::getName).toList())
                    .whenComplete((ok, e) -> { if (e != null) log.warning("No se pudo limpiar mv_dug: " + e.getMessage()); });
        }
    }

    private int tick(Vehicle v, int allowed) {
        int phase = age + (v.id.hashCode() & 0xff);
        if (v.body != null && !v.body.valid()) v.body = null;
        if (v.body == null) {
            if (phase % 10 != 0) return 0;
            World w = Bukkit.getWorld(v.world);
            if (w == null || !w.isChunkLoaded((int) Math.floor(v.x) >> 4, (int) Math.floor(v.z) >> 4)) return 0;
            v.body = new VehicleBody(v, w);
        }
        World w = v.body.root().getWorld();
        Player pilot = v.auto ? Bukkit.getPlayer(v.owner) : v.body.pilot();
        if (pilot == null) v.drill = false;
        if (pilot == null && !v.awake) {
            if (phase % 20 == 0 && !Mover.supported(w, v)) v.awake = true; // le quitaron el suelo
            return 0;
        }
        v.awake = true;
        Input in = pilot == null || v.auto ? null : pilot.getCurrentInput();
        int throttle = v.auto ? pilot == null ? 0 : 1 : in == null ? 0 : (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0);
        int steer = in == null ? 0 : (in.isRight() ? 1 : 0) - (in.isLeft() ? 1 : 0);
        boolean on = v.auto || v.drill;
        if (throttle != 0 && v.energy < v.def.driveEnergy()) throttle = 0;
        long nitro = (long) v.stat(SlotType.BOOST, "energy", 0);
        boolean before = v.boost;
        v.boost = in != null && in.isSprint() && throttle > 0 && v.module(SlotType.BOOST) != null && v.energy >= v.def.driveEnergy() + nitro;
        double ox = v.x, oy = v.y, oz = v.z;
        long energy = v.energy;
        float yaw = v.yaw;
        double moved = Mover.drive(w, v, throttle, steer, v.option(Vehicle.LOOK) && in != null ? pilot.getYaw() : Float.NaN);
        if (throttle != 0) v.energy -= v.def.driveEnergy();
        if (v.boost && moved > .02) { // contra una pared no gasta
            v.energy -= nitro;
            flames(w, v, !before);
        }
        int broken = 0;
        if (on && pilot != null && throttle >= 0) { // marcha atrás no pica
            broken = digger.dig(w, v, pilot, phase, allowed);
        } else {
            digger.stop(v);
            v.status = v.energy < v.def.driveEnergy() ? "no_energy" : on ? "on" : v.boost ? "boost" : "idle";
        }
        v.body.follow(Mover.slope(w, v));
        v.body.animate(moved, on && (v.status.equals("digging") || v.status.equals("on")));
        if (v.auto) {
            v.energy = v.def.battery();
            if (v.cargoUsed() >= v.cargo().size() - 2) for (int i = 0; i < v.cargo().size(); i++) v.cargo().extract(i, 99, false);
        }
        if (ox != v.x || oy != v.y || oz != v.z || yaw != v.yaw || energy != v.energy) {
            v.lastUsed = System.currentTimeMillis();
            changed(v);
        }
        if (pilot == null) {
            if (v.speed == 0 && v.fall == 0 && v.body.settled()) v.awake = false;
        } else if (!v.auto) {
            if (phase % 4 == 0) hud.accept(pilot, v);
            if (Math.abs(moved) > .02 && phase % 7 == 0) {
                w.playSound(v.body.root().getLocation(), Sound.ENTITY_MINECART_RIDING, .35f, (float) Math.min(1.6, .7 + Math.abs(v.speed) / 8));
            }
        }
        return broken;
    }

    /** Enciende o apaga el taladro. */
    public void toggleDrill(Vehicle v) {
        v.drill = !v.drill;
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

    /** Si el chunk recién cargado tiene algo que cuadrar. */
    public boolean unsettled(Chunk c) {
        return c.getPersistentDataContainer().has(DUG) || dugLog.waiting(key(c));
    }

    public void unload(Chunk c) {
        if (settled.remove(key(c))) dugLog.unload(key(c));
    }

    /** Cuadra el mundo y las bodegas en ese chunk, una vez por carga. */
    public void settle(Chunk c) {
        ChunkKey k = key(c);
        if (!settled.add(k)) return;
        boolean before = dugLog.waiting(k);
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
            if (v != null) changed(v);
        }
        if (!fix.clear().isEmpty() || !fix.credit().isEmpty()) {
            log.info("Chunk " + k + ": " + fix.clear().size() + " bloques ya picados y " + fix.credit().size() + " minerales devueltos tras el corte.");
        }
        ChunkDug now = dugLog.current(k);
        if (now.equals(ChunkDug.NONE)) c.getPersistentDataContainer().remove(DUG);
        else c.getPersistentDataContainer().set(DUG, PersistentDataType.BYTE_ARRAY, now.encode());
        if (before) store.settled(k, System.currentTimeMillis());
    }

    private static ChunkKey key(Chunk c) {
        return new ChunkKey(c.getWorld().getName(), c.getX(), c.getZ());
    }
}
