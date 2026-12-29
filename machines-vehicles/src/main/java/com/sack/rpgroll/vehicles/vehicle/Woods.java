package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.ArmMath;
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
final class Woods extends Rover {
    /** Columnas que mira por tick buscando troncos, y ranuras libres sin las que no empieza otro árbol. */
    private static final int COLUMNS = 64, ROOM = 8;
    /** Ticks que deja en paz un árbol con el que no pudo. */
    private static final int RETRY = 12_000;
    /** Un árbol así de alto respecto a la máquina aún lo alcanza por el pie. */
    private static final int LEVEL = 3;

    /** Los pies de los árboles, y todos sus troncos: solo se tala eso. */
    private final List<Block> trees = new ArrayList<>();
    private final Set<Long> logs = new HashSet<>();
    private final Map<Block, Integer> skip = new HashMap<>();
    private int cursor;
    private boolean scanned;
    private Block target;
    /** Lo que quedaba del árbol que dejó a medias: sin hojas ya no se reconoce como árbol. */
    private Deque<Block> left;
    private Block leftTrunk;

    Woods(Fan zone, Vehicle v, Autopilot pilot, Digger digger) {
        super(zone, zone.length(), (v.def.width() + v.def.length()) / 4, pilot, digger);
    }

    /** Si puede cortar ese bloque: de los troncos, solo los de un árbol de la zona; las hojas que puso alguien, no. */
    @Override boolean may(Block b) {
        if (Tag.LOGS.isTagged(b.getType())) return logs.contains(b.getBlockKey()) && (left == null || !left.contains(b));
        return !(b.getBlockData() instanceof Leaves l) || !l.isPersistent();
    }

    @Override boolean clears(Block b) { return (Tag.LOGS.isTagged(b.getType()) || b.getBlockData() instanceof Leaves) && may(b); }

    /** De vuelta solo corta lo que le cierra el paso, o acaba lo que empezó. */
    @Override boolean cuts(Vehicle v, Autopilot.Shift t) { return t.leg == Autopilot.Leg.OUT || !t.blocking.isEmpty() || !v.tree.isEmpty(); }

    /** Deja el árbol y la ruta donde estén. */
    @Override void pause(Vehicle v) {
        if (!v.tree.isEmpty()) {
            left = new ArrayDeque<>(v.tree);
            leftTrunk = v.trunk;
            v.tree.clear();
        }
        super.pause(v);
    }

    @Override void forget() {
        super.forget();
        target = null;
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

    // --- Ir ---

    /** De árbol en árbol. */
    @Override int out(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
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
}
