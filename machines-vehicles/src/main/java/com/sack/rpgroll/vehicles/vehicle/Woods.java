package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.drive.DriveMath;
import com.sack.rpgroll.vehicles.drive.Fan;
import com.sack.rpgroll.vehicles.drive.Flood;
import com.sack.rpgroll.vehicles.drive.Mover;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * El monte de una taladora que lleva un trabajador: qué árboles hay en su zona, cuál es el más cercano al que llega y por dónde. Los árboles
 * que se cruzan los tala; lo demás lo rodea. Sigue con la máquina aunque cambie quien la lleva; un corte solo obliga a volver a mirar.
 */
final class Woods {
    /** Por tick: columnas que mira buscando troncos y sitios a los que extiende la ruta. */
    private static final int COLUMNS = 64, SPOTS = 60;
    /** Lo que puede salirse de la zona para rodear algo, y las ranuras libres sin las que no empieza otro árbol. */
    static final int MARGIN = 6, ROOM = 8;
    /** Ticks sin avanzar que da por atascado un paso, y los que deja en paz un árbol con el que no pudo. */
    private static final int PATIENCE = 30, RETRY = 12_000;
    /** Un árbol así de alto respecto a la máquina aún lo alcanza por el pie. */
    private static final int LEVEL = 3;
    private static final int WALL = Integer.MAX_VALUE;

    private enum State { MOVING, ARRIVED, BLOCKED, STOPPED, PROTECTED }

    final Fan zone;
    private final Autopilot pilot;
    private final Digger digger;
    /** Los pies de los árboles, y todos sus troncos: solo se tala eso. */
    private final List<Block> trees = new ArrayList<>();
    private final Set<Long> logs = new HashSet<>();
    private final Map<Block, Integer> skip = new HashMap<>();
    /** Sitios en los que se atascó. */
    private final Set<Long> bad = new HashSet<>();
    private final Map<Long, Integer> columns = new HashMap<>();
    private int cursor, stuck, at;
    private boolean scanned;
    private Flood flood;
    private List<Flood.Spot> path;
    private Block target;
    /** Lo que quedaba del árbol que dejó a medias: sin hojas ya no se reconoce como árbol. */
    private Deque<Block> left;
    private Block leftTrunk;
    private State state;

    Woods(Fan zone, Autopilot pilot, Digger digger) {
        this.zone = zone;
        this.pilot = pilot;
        this.digger = digger;
    }

    /** Si puede cortar ese bloque: de los troncos, solo los de un árbol de la zona; las hojas que puso alguien, no. */
    boolean may(Block b) {
        if (Tag.LOGS.isTagged(b.getType())) return logs.contains(b.getBlockKey()) && (left == null || !left.contains(b));
        return !(b.getBlockData() instanceof Leaves l) || !l.isPersistent();
    }

    /** Deja el árbol y la ruta donde estén. */
    void pause(Vehicle v) {
        if (!v.tree.isEmpty()) {
            left = new ArrayDeque<>(v.tree);
            leftTrunk = v.trunk;
            v.tree.clear();
        }
        forget();
        stuck = 0;
    }

    private void forget() {
        flood = null;
        path = null;
        target = null;
        at = 0;
    }

    // --- Buscar árboles ---

    /** Mira unas columnas más. Cierto cuando ya las vio todas. */
    private boolean scan(World w) {
        int half = zone.lanes() * zone.width() / 2, wide = half * 2 + 1, all = (zone.length() + 1) * wide;
        double rad = Math.toRadians(zone.yaw());
        int sin = (int) Math.round(Math.sin(rad)), cos = (int) Math.round(Math.cos(rad));
        for (int i = 0; i < COLUMNS && cursor < all; i++, cursor++) {
            int deep = cursor / wide, side = cursor % wide - half;
            int x = (int) Math.floor(zone.x()) - sin * deep - cos * side, z = (int) Math.floor(zone.z()) + cos * deep - sin * side;
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            // shortcut: solo ve lo que hay a cielo abierto; un árbol bajo un techo pediría recorrer la columna entera
            Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!Tag.LOGS.isTagged(b.getType())) continue;
            while (Tag.LOGS.isTagged(b.getRelative(0, -1, 0).getType())) b = b.getRelative(0, -1, 0);
            if (!b.getRelative(0, -1, 0).isSolid()) continue; // una rama
            if (logs.contains(b.getBlockKey())) { // otro pie del mismo
                trees.add(b);
                continue;
            }
            Deque<Block> tree = Forester.tree(b);
            if (tree.isEmpty()) continue;
            trees.add(b);
            for (Block t : tree) if (Tag.LOGS.isTagged(t.getType())) logs.add(t.getBlockKey());
            cursor++; // de árbol en árbol: recorrer uno cuesta más que mirar muchas columnas
            break;
        }
        return cursor >= all;
    }

    private static boolean stands(Block base) { return base.getWorld().isChunkLoaded(base.getX() >> 4, base.getZ() >> 4) && Tag.LOGS.isTagged(base.getType()); }

    // --- Por dónde ---

    private Flood route(World w, Vehicle v, java.util.function.Predicate<Flood.Spot> goal) {
        columns.clear();
        double rad = Math.toRadians(zone.yaw()), sin = Math.sin(rad), cos = Math.cos(rad), half = zone.lanes() * zone.width() / 2.0 + MARGIN;
        double body = (v.def.width() + v.def.length()) / 4;
        Flood.Spot from = new Flood.Spot((int) Math.floor(v.x), (int) Math.round(v.y), (int) Math.floor(v.z));
        return new Flood(from, (x, z, y) -> {
            double dx = x + .5 - zone.x(), dz = z + .5 - zone.z(), deep = dz * cos - dx * sin, side = dx * cos + dz * sin;
            // Al salir de donde está puede pegarse a lo que ya tiene al lado
            boolean near = Math.max(Math.abs(x - from.x()), Math.abs(z - from.z())) < v.def.length() / 2 + 1;
            if (!near && (deep < -MARGIN || deep > zone.length() + MARGIN || Math.abs(side) > half) || bad.contains(Block.getBlockKey(x, 0, z))) return Flood.NONE;
            double r = (near ? v.def.width() / 2 : body) - .01;
            int top = Flood.NONE;
            for (int cx = (int) Math.floor(x + .5 - r); cx <= Math.floor(x + .5 + r); cx++) for (int cz = (int) Math.floor(z + .5 - r); cz <= Math.floor(z + .5 + r); cz++) {
                int t = column(w, v, cx, cz, y);
                if (t == WALL) return Flood.NONE;
                top = Math.max(top, t);
            }
            return top;
        }, goal);
    }

    /** La altura del suelo en esa columna, a un bloque como mucho de {@code y}; {@link #WALL} si no se pasa y {@link Flood#NONE} si está más hondo. */
    private int column(World w, Vehicle v, int x, int z, int y) {
        return columns.computeIfAbsent(Block.getBlockKey(x, y, z), k -> {
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return WALL;
            for (int h = y + (int) Math.ceil(v.def.height()); h >= y - 2; h--) {
                Block b = w.getBlockAt(x, h, z);
                if (b.isLiquid()) return WALL;
                if (b.isPassable() || (Tag.LOGS.isTagged(b.getType()) || b.getBlockData() instanceof Leaves) && may(b)) continue;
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

    private static float turned(Vehicle v, double off) {
        double most = v.turn() / 20;
        return (float) ((v.yaw + Math.clamp(off, -most, most)) % 360);
    }

    /** Tala lo que tenga delante o le estorbe y, si no hay nada, da un paso de la ruta. */
    private int advance(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        Fan.Pose to = next(v);
        t.blocking = to == null ? List.of() : Mover.touching(w, v, to.x(), v.y, to.z(), to.yaw());
        v.status = "heading";
        // De vuelta solo corta lo que le cierra el paso, o acaba lo que empezó
        boolean cuts = boss != null && (t.leg == Autopilot.Leg.OUT || !t.blocking.isEmpty() || !v.tree.isEmpty());
        int broken = !cuts ? 0 : digger.dig(w, v, boss, SlotType.FRONT, phase, allowed);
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
    private void avoid() {
        if (path != null && at < path.size()) bad.add(Block.getBlockKey(path.get(at).x(), 0, path.get(at).z()));
        stuck = 0;
        forget();
    }

    // --- Ir y volver ---

    /** De árbol en árbol. Devuelve cuántos bloques rompió. */
    int out(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        int now = Bukkit.getCurrentTick();
        if (!scanned) {
            v.speed = 0;
            v.status = "searching";
            scanned = scan(w);
            return 0;
        }
        if (path == null) {
            v.speed = 0;
            v.status = "searching";
            if (v.cargo().size() - v.cargoUsed() < ROOM) {
                pilot.back(v, t);
                return 0;
            }
            if (flood == null) {
                trees.removeIf(b -> !stands(b));
                skip.values().removeIf(until -> now > until);
                if (left != null && !stands(leftTrunk) && left.stream().noneMatch(Woods::stands)) left = null;
                List<Block> open = left != null ? List.of(leftTrunk) : trees.stream().filter(b -> !skip.containsKey(b)).toList();
                double reach = v.def.drillReach() + v.stats().sum("reach") - .3;
                flood = open.isEmpty() ? null : route(w, v, s -> open.stream().anyMatch(b -> near(b, s, reach)));
            }
            if (flood != null && !flood.step(SPOTS)) return 0;
            path = flood == null ? null : flood.path();
            flood = null;
            at = 0;
            if (path == null && left != null) { // ya no llega a lo que dejó a medias
                left = null;
                return 0;
            }
            if (path == null) { // nada que talar por ahora: se vuelve a mirar más tarde
                pilot.tell(t, v, "no_trees");
                again();
                t.wait = now + Autopilot.REST;
                pilot.back(v, t);
                return 0;
            }
            t.said = null;
            Flood.Spot end = path.isEmpty() ? new Flood.Spot((int) Math.floor(v.x), (int) Math.round(v.y), (int) Math.floor(v.z)) : path.getLast();
            target = left != null ? leftTrunk : trees.stream().filter(b -> !skip.containsKey(b)).min(java.util.Comparator.comparingDouble(b -> far(b, end))).orElse(null);
            return 0;
        }
        if (target == null || v.tree.isEmpty() && left == null && !stands(target)) { // talado, quizá de camino
            forget();
            return 0;
        }
        int broken = advance(w, v, t, boss, phase, allowed);
        switch (state) {
            case STOPPED -> pilot.back(v, t);
            case PROTECTED -> {
                pilot.tell(t, v, "protected");
                skip.put(target, now + RETRY);
                left = null;
                avoid();
            }
            case BLOCKED -> avoid();
            case ARRIVED -> face(w, v, now);
            case MOVING -> { }
        }
        return broken;
    }

    /** Ya está al pie: lo encara y lo tala. */
    private void face(World w, Vehicle v, int now) {
        if (left != null) {
            v.trunk = leftTrunk;
            v.tree.addAll(left);
            left = null;
            return;
        }
        double off = ArmMath.off(v.yaw, Math.toDegrees(Math.atan2(v.x - target.getX() - .5, target.getZ() + .5 - v.z)));
        if (Math.abs(off) > 2 && Mover.to(w, v, v.x, v.z, turned(v, off), 0)) return;
        if (++stuck <= PATIENCE) return;
        skip.put(target, now + RETRY);
        stuck = 0;
        forget();
    }

    private static double far(Block b, Flood.Spot s) { return Math.hypot(b.getX() - s.x(), b.getZ() - s.z()); }

    private static boolean near(Block b, Flood.Spot s, double reach) { return far(b, s) <= reach && Math.abs(b.getY() - s.y()) <= LEVEL; }

    private void again() {
        scanned = false;
        cursor = 0;
        trees.clear();
        logs.clear();
        bad.clear();
    }

    /** A casa. */
    int back(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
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
