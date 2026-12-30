package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.DriveMath;
import com.sack.rpgroll.vehicles.drive.Fan;
import com.sack.rpgroll.vehicles.drive.Mover;
import com.sack.rpgroll.vehicles.drive.Quarry;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Una máquina que lleva un trabajador: sale de donde está aparcada, trabaja, vuelve, descarga en su cofre y sale otra vez. Una perforadora cava
 * una galería y vuelve marcha atrás por ella; una taladora va de árbol en árbol ({@link Woods}), y una excavadora abre un hoyo ({@link Pit}).
 * Lo hace en nombre de quien lo contrató y solo con él conectado: las protecciones solo entienden de jugadores.
 */
public final class Autopilot {
    /** Ticks: lo que espera si se acabó el mundo cargado, lo que da por atascada la vuelta, y cada cuánto vacía. */
    static final int REST = 1200;
    private static final int STUCK = 200, UNLOAD_EVERY = 10;
    private static final double DROP = 3;
    /** De cuánto en cuánto se ensancha la zona de una taladora o de una excavadora. */
    public static final int PLOT = 8;
    /** Con menos vuelve; y en casa espera hasta tener esto. */
    private static final double RETURN = .1, LEAVE = .3;
    /** De pie no cabe en la cabina: mientras conduce es más pequeño. No se guarda con él. */
    private static final AttributeModifier SMALL = new AttributeModifier(new NamespacedKey("rpgroll_vehicles", "driver"), -.35, AttributeModifier.Operation.ADD_SCALAR);
    /** Con skin lo que se ve es un maniquí de Workers, que no encoge: baja del asiento. */
    private static final double SUNK = .6;

    enum Leg { OUT, BACK, HOME }

    /** Un minero a los mandos. No se guarda: tras un corte, otro (o el mismo) la toma por donde quedó. */
    static final class Shift {
        final UUID worker, boss;
        final Location rest;
        Leg leg = Leg.HOME;
        double s;
        int until, wait, stuck;
        /** Dio por acabada la galería. */
        boolean over;
        /** No hay camino a casa. */
        boolean lost;
        /** Lo último que se le dijo a su jefe: la cola de una clave {@code mine.}. */
        String said;
        /** Lo que le estorba para dar el siguiente paso; se quita antes que nada. */
        List<Block> blocking = List.of();

        Shift(UUID worker, UUID boss, Location rest) {
            this.worker = worker;
            this.boss = boss;
            this.rest = rest;
        }
    }

    private final VehicleService service;
    private final UtilitiesApi api;
    private final Digger digger;
    private final LangManager lang;
    private final Map<UUID, Vehicle> aboard = new HashMap<>();

    Autopilot(VehicleService service, UtilitiesApi api, Digger digger, LangManager lang) {
        this.service = service;
        this.api = api;
        this.digger = digger;
        this.lang = lang;
    }

    // --- El encargo ---

    /** Lo que un trabajador hace con una máquina: {@code key}, sus textos, su menú y sus dibujos; {@code id}, el oficio. */
    public enum Job {
        DRILL("mine", "driller"), FELL("fell", "feller"), DIG("dig", "digger");

        public final String key, id;

        Job(String key, String id) {
            this.key = key;
            this.id = id;
        }
    }

    /** Lo que puede hacer un trabajador con ella tal como está, o null. */
    public static Job job(Vehicle v) {
        var m = v.module(SlotType.FRONT);
        if (m == null || !v.def.slots().containsKey(SlotType.FRONT) || v.def.fixed() || v.def.rails()) return null;
        Work work = m.work(), head = v.head();
        if (work.type() == Work.Type.ARM) {
            return v.def.turret() && work.shape() == Work.Shape.JOINTED && head != null && head.type() == Work.Type.HEAD && head.only().empty() && !head.fell() && !v.lifts() && !v.pours() ? Job.DIG : null;
        }
        if (work.type() != Work.Type.DIG) return null;
        if (work.fell()) return Job.FELL;
        return work.only().empty() && !work.level() && work.width() == 0 && work.height() == 0 && v.def.tunnelWidth() >= v.def.width() && v.def.tunnelHeight() >= v.def.height() ? Job.DRILL : null;
    }

    /** Lo más hondo que puede ser un hoyo de ese largo. */
    public static int deepest(Vehicle v, int length) { return Quarry.deepest(length, v.def.width(), v.def.length()); }

    /** Pone o cambia el encargo desde donde está aparcada. Null si vale; si no, la clave de por qué no. */
    public String assign(Vehicle v, int length, int lanes, int depth, boolean on) {
        Job job = job(v);
        if (job == null) return "mine.parked";
        if (v.shift != null || v.mine != null && v.mine.on()) return "mine.working";
        if (v.body == null || v.speed != 0 || v.towedBy != null || v.tow != null || v.hungBy != null || v.reeledBy != null || v.reeled != null) return "mine.parked";
        boolean odd = job == Job.DIG || v.def.tunnelWidth() % 2 == 1;
        int width = job == Job.DRILL ? v.def.tunnelWidth() : PLOT, deep = job == Job.DIG ? Math.clamp(depth, 1, deepest(v, length)) : 0;
        double x = odd ? Math.floor(v.x) + .5 : Math.round(v.x), z = odd ? Math.floor(v.z) + .5 : Math.round(v.z);
        float yaw = Math.round(v.yaw / 90) * 90, was = v.yaw;
        if (on) { // recta y al borde de los bloques, para que las galerías salgan justas
            v.yaw = yaw;
            if (!Mover.free(v.body.root().getWorld(), v, x, v.y, z)) {
                v.yaw = was;
                return "mine.room";
            }
            v.x = x;
            v.z = z;
            v.awake = true;
        }
        Fan zone = new Fan(x, z, yaw, length, job == Job.DRILL ? Math.min(lanes, Fan.most(length, width)) : lanes, width);
        MineJob old = v.mine;
        boolean same = old != null && old.zone().equals(zone) && old.depth() == deep && !old.done(); // pararla y volver a ponerla no repite lo cavado
        v.mine = new MineJob(zone, Math.round(v.y * 100) / 100.0, same ? old.lane() : 0, deep, on);
        v.rover = null;
        service.changed(v);
        return null;
    }

    /** Deja de trabajar: si va por ahí, antes vuelve a su sitio. */
    public void stop(Vehicle v) {
        MineJob j = v.mine;
        if (j == null) return;
        v.mine = j.on(false);
        service.changed(v);
    }

    /** Dibuja el borde de la zona a quien la encarga. */
    public void show(Player p, Vehicle v) {
        MineJob j = v.mine;
        if (j == null || !p.getWorld().getName().equals(v.world)) return;
        Fan f = j.zone();
        boolean pit = j.depth() > 0;
        double half = f.lanes() * f.width() / 2.0 + (pit ? .5 : 0), rad = Math.toRadians(f.yaw()), sin = Math.sin(rad), cos = Math.cos(rad), start = pit ? Quarry.start(v.def.length()) - .5 : 0, end = start + f.length();
        for (double t = 0; t <= 1; t += 1.0 / (f.length() + 1)) {
            double out = start + f.length() * t;
            for (double side : new double[] {-half, half}) dot(p, f.x() - sin * out - cos * side, j.y() + .3, f.z() + cos * out - sin * side);
            double side = -half + 2 * half * t;
            dot(p, f.x() - sin * end - cos * side, j.y() + .3, f.z() + cos * end - sin * side);
            if (pit) dot(p, f.x() - sin * start - cos * side, j.y() + .3, f.z() + cos * start - sin * side);
        }
    }

    private static void dot(Player p, double x, double y, double z) { p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, EDGE); }

    private static final Particle.DustOptions EDGE = new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.6f);

    // --- El minero ---

    /** La máquina para ese oficio, con encargo y sin nadie, más cercana a su hogar; null si no hay o quien lo contrató no está conectado. */
    public Vehicle open(UUID boss, Location home, double reach, Job job) {
        if (Bukkit.getPlayer(boss) == null) return null;
        return service.all().stream().filter(v -> home.getWorld().getName().equals(v.world) && v.mine != null && v.mine.on() && !v.mine.done() && v.shift == null
                        && far(v, home) <= reach * reach && ready(v) && job(v) == job && v.mine.depth() > 0 == (job == Job.DIG) && allows(v, boss))
                .min(Comparator.comparingDouble(v -> far(v, home))).orElse(null);
    }

    private boolean allows(Vehicle v, UUID boss) { return v.owner.equals(boss) || api.trusts(v.owner, boss); }

    /** Se mide desde donde aparca: a medio cavar puede estar lejos. */
    private static double far(Vehicle v, Location l) {
        double dx = v.mine.zone().x() - l.getX(), dy = v.mine.y() - l.getY(), dz = v.mine.zone().z() - l.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean ready(Vehicle v) {
        return v.body != null && v.body.pilot() == null && job(v) != null && v.towedBy == null && v.tow == null && v.hungBy == null && v.reeledBy == null;
    }

    /** Sube. {@code rest}: su hogar, donde queda si al bajar no hay nadie delante. Falso si la máquina ya no está en su ruta. */
    public boolean board(Vehicle v, LivingEntity worker, UUID boss, Location rest, int ticks) {
        if (v.shift != null || v.mine == null || !ready(v)) return false;
        Shift t = new Shift(worker.getUniqueId(), boss, rest);
        Fan zone = v.mine.zone();
        double out = Math.hypot(v.x - zone.x(), v.z - zone.z());
        if (job(v) == Job.DRILL) t.s = zone.near(v.mine.lane(), v.x, v.z);
        else t.s = out < .05 ? 0 : out < Math.hypot(zone.length(), zone.lanes() * zone.width() / 2.0) + Rover.MARGIN * 2 + v.def.length() ? out : -1;
        if (t.s < 0) { // la movieron
            stop(v);
            tell(t, v, "moved");
            return false;
        }
        t.leg = t.s < .05 ? Leg.HOME : Leg.BACK;
        if (job(v) != Job.FELL || !(v.rover instanceof Woods)) v.rover = null; // desde el último pudo cambiar de herramienta
        t.until = Bukkit.getCurrentTick() + ticks;
        v.shift = t;
        v.awake = true;
        aboard.put(t.worker, v);
        resize(worker, true);
        return true;
    }

    /** La máquina que lleva, o null. */
    public Vehicle driven(UUID worker) { return aboard.get(worker); }

    /** Sigue al menos esos ticks más. Sin esto (de noche, con hambre, despedido) vuelve y se baja. */
    public void keep(Vehicle v, int ticks) { if (v.shift != null) v.shift.until = Bukkit.getCurrentTick() + ticks; }

    /** Suelta los mandos ya, esté donde esté. */
    void leave(Vehicle v) {
        Shift t = v.shift;
        if (t == null) return;
        if (v.rover != null) v.rover.pause(v);
        v.shift = null;
        v.drill = false;
        v.speed = 0;
        digger.stop(v);
        aboard.remove(t.worker);
        if (!(Bukkit.getEntity(t.worker) instanceof LivingEntity e) || !e.isValid()) return;
        resize(e, false);
        e.setFallDistance(0);
        World w = e.getWorld();
        if (t.rest != null && w.equals(t.rest.getWorld()) && t.rest.isChunkLoaded() && e.getLocation().getNearbyPlayers(32).isEmpty()) {
            e.teleport(t.rest);
            return;
        }
        double rad = Math.toRadians(v.yaw), out = v.def.width() / 2 + .6; // al lado, si cabe; si no, se queda donde estaba, que es hueco
        for (int side : new int[] {1, -1}) {
            Block b = w.getBlockAt((int) Math.floor(v.x - Math.cos(rad) * out * side), (int) Math.floor(v.y + .1), (int) Math.floor(v.z - Math.sin(rad) * out * side));
            if (!b.isPassable() || !b.getRelative(BlockFace.UP).isPassable() || !b.getRelative(BlockFace.DOWN).isSolid()) continue;
            e.teleport(b.getLocation().add(.5, 0, .5));
            return;
        }
        e.teleport(new Location(w, v.x, v.y + .05, v.z));
    }

    /** La clave de ese aviso para quien lleva esa máquina. */
    public static String text(Vehicle v, String what) {
        Job job = job(v);
        return (job == null ? Job.DRILL : job).key + "." + what;
    }

    void tell(Shift t, Vehicle v, String what) {
        if (what.equals(t.said)) return; // una vez por motivo
        t.said = what;
        Player p = Bukkit.getPlayer(t.boss);
        if (p != null) lang.send(p, text(v, what), "x", (int) Math.floor(v.x), "y", (int) Math.floor(v.y), "z", (int) Math.floor(v.z));
    }

    // --- Cada tick ---

    /** Devuelve cuántos bloques rompió. */
    int tick(World w, Vehicle v, int phase, int allowed) {
        Shift t = v.shift;
        int now = Bukkit.getCurrentTick();
        if (!ready(v) || v.mine == null || !(Bukkit.getEntity(t.worker) instanceof LivingEntity body) || !body.isValid()) {
            leave(v);
            return 0;
        }
        Player boss = Bukkit.getPlayer(t.boss);
        MineJob job = v.mine;
        boolean go = job.on() && !job.done() && now < t.until && boss != null && allows(v, t.boss);
        double ox = v.x, oz = v.z;
        Job what = job(v);
        if (what == Job.DRILL) v.rover = null;
        else if (v.rover == null) v.rover = what == Job.DIG ? new Pit(job, v, this, digger) : new Woods(job.zone(), v, this, digger);
        int broken = 0;
        t.blocking = List.of();
        if (v.rover != null && !Mover.supported(w, v)) { // primero, que acabe de caer: la ruta sale de donde se pose
            Mover.to(w, v, v.x, v.z, v.yaw, 0);
            return 0;
        }
        switch (t.leg) {
            case HOME -> home(w, v, t, job, go, now, phase);
            case OUT -> {
                boolean midway = v.rover != null && !v.tree.isEmpty() && boss != null; // el árbol empezado se acaba
                v.drill = v.rover == null || v.drill;
                if (!go && !midway || v.energy < reserve(v, t)) back(v, t);
                else if (v.overheated) {
                    v.speed = 0;
                    v.status = "hot";
                    digger.stop(v);
                } else if (v.rover != null) broken = v.rover.out(w, v, t, boss, phase, allowed);
                else if (phase % 5 == 0 && lava(w, v, t)) {
                    tell(t, v, "lava");
                    over(v, t);
                } else broken = out(w, v, t, job, boss, phase, allowed);
            }
            case BACK -> broken = v.rover != null ? v.rover.back(w, v, t, boss, phase, allowed) : reverse(w, v, t, job, boss, phase, allowed);
        }
        if (v.shift == null) return broken;
        if (v.x != ox || v.z != oz) v.energy = Math.max(0, v.energy - v.driveEnergy());
        // Donde no lo ve nadie, de vez en cuando
        if (phase % 20 == 0 || !body.getLocation().getNearbyPlayers(48).isEmpty()) sit(w, v, body);
        return broken;
    }

    private static void resize(LivingEntity e, boolean small) {
        AttributeInstance scale = e.getAttribute(Attribute.SCALE);
        if (scale == null) return;
        scale.removeModifier(SMALL.getKey());
        if (small && !e.isInvisible()) scale.addTransientModifier(SMALL);
    }

    private void sit(World w, Vehicle v, LivingEntity body) {
        double rad = Math.toRadians(v.yaw);
        Location at = new Location(w, v.x - Math.sin(rad) * v.def.seatZ(), v.y + v.def.seat() - (body.isInvisible() ? SUNK : 0), v.z + Math.cos(rad) * v.def.seatZ(), v.yaw, 0);
        body.setFallDistance(0);
        body.setVelocity(new org.bukkit.util.Vector());
        if (body.getLocation().distanceSquared(at) > 1e-4 || Math.abs(body.getYaw() - v.yaw) > .5) body.teleport(at);
        body.setBodyYaw(v.yaw);
    }

    /** Lo que se guarda para volver, con holgura. */
    private static double reserve(Vehicle v, Shift t) {
        // Rodeando nunca se vuelve en línea recta
        if (v.rover != null) return Math.max(v.battery() * RETURN, 3 * Math.hypot(v.x - v.rover.zone.x(), v.z - v.rover.zone.z()) * 20 / Math.max(.1, v.def.forward() * v.stats().mul("speed")) * v.driveEnergy());
        return Math.max(v.battery() * RETURN, 1.5 * t.s * 20 / Math.max(.1, v.def.reverse()) * v.driveEnergy());
    }

    /** Apunta cuántas capas del hoyo lleva hechas. */
    void progress(Vehicle v, int layers) {
        v.mine = v.mine.at(layers);
        service.changed(v);
    }

    void back(Vehicle v, Shift t) {
        if (v.rover != null) v.rover.pause(v);
        t.leg = Leg.BACK;
        v.speed = 0;
        v.drill = false;
        digger.stop(v);
    }

    /** Esa galería no da más de sí: a por la siguiente, después de descargar. */
    private void over(Vehicle v, Shift t) {
        t.over = true;
        back(v, t);
    }

    private int out(World w, Vehicle v, Shift t, MineJob job, Player boss, int phase, int allowed) {
        v.speed = DriveMath.speed(v.speed, 1, v.maxSpeed(), v.def.reverse(), v.acceleration());
        double s = Math.min(t.s + v.speed / 20, job.zone().total(job.lane()));
        Fan.Pose to = job.zone().pose(job.lane(), s);
        if (!w.isChunkLoaded((int) Math.floor(to.x()) >> 4, (int) Math.floor(to.z()) >> 4)) { // hasta ahí llega el mundo cargado
            t.wait = Bukkit.getCurrentTick() + REST;
            back(v, t);
            return 0;
        }
        t.blocking = Mover.touching(w, v, to.x(), v.y, to.z(), to.yaw());
        int broken = digger.dig(w, v, boss, SlotType.FRONT, phase, allowed);
        switch (v.status) {
            case "full", "no_energy" -> {
                back(v, t);
                return broken;
            }
            case "protected" -> {
                tell(t, v, "protected");
                over(v, t);
                return broken;
            }
            default -> { }
        }
        if (Mover.hole(w, v, to.x(), to.z(), to.yaw()) || Math.abs(v.y - job.y()) > DROP) {
            over(v, t); // una cueva: no se tira a ella
            return broken;
        }
        if (Mover.to(w, v, to.x(), to.z(), to.yaw(), 1)) {
            t.s = s;
            t.stuck = 0;
            if (s >= job.zone().total(job.lane()) - 1e-6 && !v.status.equals("digging")) over(v, t);
        } else {
            v.speed = 0;
            // Algo que no puede romper, o que no deja de caer
            if (v.status.equals("digging")) t.stuck = 0;
            else if (++t.stuck > 40) over(v, t);
        }
        return broken;
    }

    private int reverse(World w, Vehicle v, Shift t, MineJob job, Player boss, int phase, int allowed) {
        v.speed = DriveMath.speed(v.speed, -1, v.maxSpeed(), v.def.reverse(), v.acceleration());
        double s = Math.max(0, t.s + v.speed / 20);
        Fan.Pose to = job.zone().pose(job.lane(), s);
        if (v.energy < v.driveEnergy()) {
            v.speed = 0;
            v.status = "no_energy";
            tell(t, v, "stranded");
            if (Bukkit.getCurrentTick() >= t.until) leave(v);
            return 0;
        }
        if (Mover.to(w, v, to.x(), to.z(), to.yaw(), 1)) {
            v.status = "returning";
            t.s = s;
            t.stuck = 0;
            if (s <= 0) {
                t.leg = Leg.HOME;
                v.speed = 0;
                if (t.over) {
                    t.over = false;
                    v.mine = job.at(job.lane() + 1);
                    service.changed(v);
                }
            }
            return 0;
        }
        v.speed = 0;
        if (++t.stuck == STUCK) tell(t, v, "blocked");
        if (t.stuck > STUCK && Bukkit.getCurrentTick() >= t.until) {
            leave(v);
            return 0;
        }
        if (t.stuck < 20 || boss == null) return 0;
        t.blocking = Mover.touching(w, v, to.x(), v.y, to.z(), to.yaw()); // grava que cayó detrás: se la come
        return digger.dig(w, v, boss, SlotType.FRONT, phase, allowed);
    }

    private void home(World w, Vehicle v, Shift t, MineJob job, boolean go, int now, int phase) {
        v.drill = false;
        if (phase % UNLOAD_EVERY != 0 || unload(w, v, t)) return;
        if (job.done()) {
            tell(t, v, "done");
            stop(v);
            go = false;
        }
        if (!go) {
            v.status = "idle";
            leave(v);
            return;
        }
        if (now < t.wait || v.overheated) {
            if (v.rover instanceof Woods) v.status = "growing";
            return;
        }
        if (v.cargoUsed() > v.cargo().size() / 2) {
            v.status = "full";
            tell(t, v, "full");
        } else if (v.energy < v.battery() * LEAVE) {
            v.status = "no_energy";
            tell(t, v, "no_energy");
        } else {
            t.leg = Leg.OUT;
            if (!"no_trees".equals(t.said)) t.said = null;
        }
    }

    /** Pasa a su cofre lo que quepa de una vez, por el mismo camino que las cintas. Falso si no movió nada. */
    private boolean unload(World w, Vehicle v, Shift t) {
        Attendant attendant = service.attendant();
        Block to = attendant == null ? null : attendant.chest(v, v.leaveIn, t.boss);
        if (to == null || service.processor().empty(v, to, 64, false) == 0) return false;
        v.status = "unloading";
        w.playSound(v.body.root().getLocation(), org.bukkit.Sound.BLOCK_BARREL_CLOSE, .4f, 1.4f);
        return true;
    }

    /** Si la pila de esa ranura se queda en la bodega: el combustible y las antorchas que gasta ella misma, y una de cada brote para replantar. */
    static boolean keeps(Vehicle v, int slot) {
        ItemStack s = v.cargo().get(slot);
        if (Tag.SAPLINGS.isTagged(s.getType()) && job(v) == Job.FELL) {
            for (int i = 0; i < slot; i++) if (v.cargo().get(i).getType() == s.getType()) return false;
            return true;
        }
        if (Vehicle.lifted(s) || s.getType() == Material.TORCH && v.stats().has("torches")) return true;
        return !s.hasItemMeta() && v.fitted().stream().anyMatch(m -> m.stat("burn", 0) > 0 && m.items().has(s.getType()));
    }

    /** Si hay lava en lo que va a cavar o pegada a ello. */
    private boolean lava(World w, Vehicle v, Shift t) {
        List<Block> look = new ArrayList<>(t.blocking);
        Digger.ahead(w, v, SlotType.FRONT, v.module(SlotType.FRONT).work()).forEach(look::addAll);
        for (Block b : look) {
            if (b.getType() == Material.LAVA) return true;
            for (BlockFace f : new BlockFace[] {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                int x = b.getX() + f.getModX(), z = b.getZ() + f.getModZ();
                if (w.isChunkLoaded(x >> 4, z >> 4) && w.getBlockAt(x, b.getY() + f.getModY(), z).getType() == Material.LAVA) return true;
            }
        }
        return false;
    }
}
