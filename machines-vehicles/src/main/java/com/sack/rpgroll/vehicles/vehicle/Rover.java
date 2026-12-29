package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.drive.DriveMath;
import com.sack.rpgroll.vehicles.drive.Fan;
import com.sack.rpgroll.vehicles.drive.Flood;
import com.sack.rpgroll.vehicles.drive.Mover;
import org.bukkit.Bukkit;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Lo que sabe del terreno una máquina que lleva un trabajador y que busca su camino: a dónde va, por dónde y cómo vuelve. Sigue con la máquina
 * aunque cambie quien la lleva; un corte solo obliga a volver a mirar.
 */
abstract class Rover {
    /** Sitios por tick a los que extiende la ruta, y lo que puede salirse de la zona para rodear algo. */
    static final int SPOTS = 60, MARGIN = 6;
    /** Ticks sin avanzar que da por atascado un paso. */
    static final int PATIENCE = 30;
    private static final int WALL = Integer.MAX_VALUE;

    enum State { MOVING, ARRIVED, BLOCKED, STOPPED, PROTECTED }

    final Fan zone;
    final Autopilot pilot;
    final Digger digger;
    /** Hasta dónde llega la zona desde donde aparca. */
    private final int extent;
    /** Lo que ocupa hacia cada lado, para la ruta. */
    private final double body;
    /** Sitios en los que se atascó. */
    final Set<Long> bad = new HashSet<>();
    private final Map<Long, Integer> columns = new HashMap<>();
    int stuck, at;
    Flood flood;
    List<Flood.Spot> path;
    State state;

    Rover(Fan zone, int extent, double body, Autopilot pilot, Digger digger) {
        this.zone = zone;
        this.extent = extent;
        this.body = body - .01;
        this.pilot = pilot;
        this.digger = digger;
    }

    /** Si puede quitar ese bloque. */
    abstract boolean may(Block b);

    /** Si ese bloque no le cierra el paso porque lo quita yendo. */
    abstract boolean clears(Block b);

    /** Si en marcha trabaja con lo que lleva delante. */
    abstract boolean cuts(Vehicle v, Autopilot.Shift t);

    /** Un tick de trabajo. Devuelve cuántos bloques rompió. */
    abstract int out(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed);

    /** Lo deja todo donde esté. */
    void pause(Vehicle v) {
        forget();
        stuck = 0;
    }

    void forget() {
        flood = null;
        path = null;
        at = 0;
    }

    // --- Por dónde ---

    final Flood route(World w, Vehicle v, Predicate<Flood.Spot> goal) {
        return route(w, v, new Flood.Spot((int) Math.floor(v.x), (int) Math.round(v.y), (int) Math.floor(v.z)), goal);
    }

    final Flood route(World w, Vehicle v, Flood.Spot from, Predicate<Flood.Spot> goal) {
        columns.clear();
        double rad = Math.toRadians(zone.yaw()), sin = Math.sin(rad), cos = Math.cos(rad), half = zone.lanes() * zone.width() / 2.0 + MARGIN;
        return new Flood(from, (x, z, y) -> {
            double dx = x + .5 - zone.x(), dz = z + .5 - zone.z(), deep = dz * cos - dx * sin, side = dx * cos + dz * sin;
            // Al salir de donde está puede pegarse a lo que ya tiene al lado
            boolean near = Math.max(Math.abs(x - from.x()), Math.abs(z - from.z())) < v.def.length() / 2 + 1;
            if (!near && (deep < -MARGIN || deep > extent + MARGIN || Math.abs(side) > half) || bad.contains(Block.getBlockKey(x, 0, z))) return Flood.NONE;
            int top = Flood.NONE;
            for (int cx = (int) Math.floor(x + .5 - body); cx <= Math.floor(x + .5 + body); cx++) for (int cz = (int) Math.floor(z + .5 - body); cz <= Math.floor(z + .5 + body); cz++) {
                int t = column(w, v, cx, cz, y);
                if (t == WALL && near && Math.max(Math.abs(cx - x), Math.abs(cz - z)) > v.def.width() / 2 + .49) continue;
                if (t == WALL) return Flood.NONE;
                top = Math.max(top, t);
            }
            // Con el centro en el aire se sostiene de una esquina, y al girar se queda sin apoyo
            return top < y - 1 || column(w, v, x, z, y) < top - 1 ? Flood.NONE : top;
        }, goal);
    }

    /** La altura del suelo en esa columna, hasta un bloque más que {@code y} y dos menos; {@link #WALL} si no se pasa y {@link Flood#NONE} si está más hondo. */
    private int column(World w, Vehicle v, int x, int z, int y) {
        return columns.computeIfAbsent(Block.getBlockKey(x, y, z), k -> {
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return WALL;
            for (int h = y + (int) Math.ceil(v.def.height()); h >= y - 3; h--) {
                Block b = w.getBlockAt(x, h, z);
                if (b.isLiquid()) return WALL;
                if (b.isPassable() || clears(b)) continue;
                if (Tag.FENCES.isTagged(b.getType()) || Tag.WALLS.isTagged(b.getType()) || Tag.FENCE_GATES.isTagged(b.getType())) return WALL;
                int top = b.getType().isOccluding() ? h + 1 : (int) Math.ceil(b.getBoundingBox().getMaxY() - .1);
                return top > y + 1 ? WALL : top;
            }
            return Flood.NONE;
        });
    }

    /** Dónde estaría en el próximo tick; null si ya llegó al final de la ruta. */
    private Fan.Pose next(Vehicle v) {
        for (; at < path.size(); at++) {
            Flood.Spot s = path.get(at);
            double dx = s.x() + .5 - v.x, dz = s.z() + .5 - v.z, far = Math.hypot(dx, dz);
            if (far > (at == path.size() - 1 ? .05 : .5)) return toward(v, dx, dz, far);
        }
        return null;
    }

    /** Un paso hacia ahí, o solo el giro si no lo tiene de frente. */
    private static Fan.Pose toward(Vehicle v, double dx, double dz, double far) {
        double off = ArmMath.off(v.yaw, Math.toDegrees(Math.atan2(-dx, dz)));
        float yaw = turned(v, off);
        if (Math.abs(off) > 50 && far > .3) {
            v.speed = 0;
            return new Fan.Pose(v.x, v.z, yaw);
        }
        v.speed = DriveMath.speed(v.speed, 1, v.maxSpeed(), v.def.reverse(), v.acceleration());
        double step = Math.min(v.speed / 20, far);
        return new Fan.Pose(v.x + dx / far * step, v.z + dz / far * step, far > .3 ? yaw : v.yaw);
    }

    static float turned(Vehicle v, double off) {
        double most = v.turn() / 20;
        return (float) ((v.yaw + Math.clamp(off, -most, most)) % 360);
    }

    /** Quita lo que le estorbe y, si no hay nada, da un paso de la ruta. */
    final int advance(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        Fan.Pose to = next(v);
        t.blocking = to == null ? List.of() : Mover.touching(w, v, to.x(), v.y, to.z(), to.yaw());
        v.status = "heading";
        int broken = boss == null || !cuts(v, t) ? 0 : digger.dig(w, v, boss, SlotType.FRONT, phase, allowed);
        v.drill = v.status.equals("digging");
        state = switch (v.status) {
            case "digging" -> State.MOVING;
            case "full", "no_energy" -> State.STOPPED;
            case "protected" -> State.PROTECTED;
            default -> null;
        };
        if (state != null) {
            v.speed = 0;
            stuck = 0;
            return broken;
        }
        v.status = "heading";
        if (to == null) {
            v.speed = 0;
            state = State.ARRIVED;
        } else if (!Mover.hole(w, v, to.x(), to.z(), to.yaw()) && Mover.to(w, v, to.x(), to.z(), to.yaw(), 1)) {
            stuck = 0;
            state = State.MOVING;
        } else {
            v.speed = 0;
            state = ++stuck > PATIENCE ? State.BLOCKED : State.MOVING;
        }
        return broken;
    }

    /** Ese paso no se puede dar: la próxima ruta va por otro lado. */
    final void avoid() {
        if (path != null && at < path.size()) bad.add(Block.getBlockKey(path.get(at).x(), 0, path.get(at).z()));
        stuck = 0;
        forget();
    }

    // --- Volver ---

    /** A casa. */
    final int back(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        double dx = zone.x() - v.x, dz = zone.z() - v.z, far = Math.hypot(dx, dz);
        if (far < .75) { // las últimas maniobras: a su sitio exacto y mirando como estaba
            v.status = "returning";
            v.speed = 0;
            double off = ArmMath.off(v.yaw, zone.yaw());
            boolean ok = far > 1e-3 ? Mover.to(w, v, v.x + dx * Math.min(1, .05 / far), v.z + dz * Math.min(1, .05 / far), v.yaw, 1)
                    : Math.abs(off) > .01 && Mover.to(w, v, zone.x(), zone.z(), turned(v, off), 0);
            if (ok) {
                stuck = 0;
                return 0;
            }
            if (far <= 1e-3 && Math.abs(off) <= .01 || ++stuck > PATIENCE) { // si no cabe recta, ahí se queda
                stuck = 0;
                forget();
                t.leg = Autopilot.Leg.HOME;
            }
            return 0;
        }
        if (v.energy < v.driveEnergy()) {
            v.speed = 0;
            v.status = "no_energy";
            pilot.tell(t, v, "stranded");
            if (Bukkit.getCurrentTick() >= t.until) pilot.leave(v);
            return 0;
        }
        if (path == null) {
            v.speed = 0;
            v.status = "returning";
            if (Bukkit.getCurrentTick() < t.wait && t.lost) {
                if (Bukkit.getCurrentTick() >= t.until) pilot.leave(v);
                return 0;
            }
            if (flood == null) flood = route(w, v, s -> s.x() == (int) Math.floor(zone.x()) && s.z() == (int) Math.floor(zone.z()));
            if (!flood.step(SPOTS)) return 0;
            path = flood.path();
            flood = null;
            at = 0;
            t.lost = path == null;
            if (path == null) { // lo tapiaron: lo reintenta de vez en cuando
                pilot.tell(t, v, "blocked");
                bad.clear();
                t.wait = Bukkit.getCurrentTick() + 200;
            }
            return 0;
        }
        int broken = advance(w, v, t, boss, phase, allowed);
        if (v.status.equals("heading")) v.status = "returning";
        if (state == State.BLOCKED || state == State.PROTECTED) avoid();
        else if (state == State.STOPPED && ++stuck > PATIENCE) avoid(); // lleno, y con un árbol en medio
        else if (state == State.ARRIVED) forget();
        return broken;
    }
}
