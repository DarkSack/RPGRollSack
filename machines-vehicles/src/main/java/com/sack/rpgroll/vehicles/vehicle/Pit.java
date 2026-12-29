package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.Fan;
import com.sack.rpgroll.vehicles.drive.Flood;
import com.sack.rpgroll.vehicles.drive.Quarry;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

/**
 * El hoyo que abre una excavadora que lleva un trabajador. Va por capas, de arriba abajo: se pone donde alcance lo que queda de la capa, lo quita con
 * el brazo y, cuando no queda nada, empieza la siguiente. Antes de tocar una capa mira por dónde podrá volver a casa cuando esté quitada, y solo cava
 * desde esos sitios: si no, lo que se deja (agua, lava, lo protegido) la acabaría encerrando.
 */
final class Pit extends Rover {
    /** Por tick: columnas que mira, y permisos que pregunta. */
    private static final int COLUMNS = 128, ASKS = 8;
    /** Lo más que cuenta desde un sitio, y a ojo: bloques que cava y que anda por segundo, y lo que tarda en girar y colocarse. */
    private static final double MOST = 150, DIGS = 5, WALKS = 3, TURNS = 2;
    /** A ojo, en ticks: lo que tarda una palada, y el brazo en girar un radián. Alargarlo un bloque es más o menos uno. */
    private static final double BITE = 8, SPIN = 10;
    /** Lo más alto que quita sobre el suelo. */
    private static final int TALL = 24;
    /** Ticks que espera a que el brazo llegue. */
    private static final int LATE = 60;
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private final Quarry shape;
    private final int ground;
    /** La capa que toca. Las que falten por quitar en ella, y las columnas que se dejan: protegidas, mojadas, demasiado duras o sin camino. */
    private int layer, cursor, aimed;
    private boolean measured, filled, planned, planning;
    private final BitSet left = new BitSet(), skip = new BitSet();
    /** Las de esta capa por las que ya preguntó si se pueden romper. */
    private final BitSet asked = new BitSet();
    /** Desde dónde puede cavar esta capa sin quedarse encerrada, y lo que alcanza desde ahí. */
    private final Set<Long> safe = new HashSet<>();
    private final BitSet covered = new BitSet();
    /** El sitio que más rinde de los que lleva mirados. */
    private Flood.Spot goal;
    private double best;
    private Block last;
    /** Lo que ya le dijo a su jefe: una vez por motivo. */
    private final Set<String> told = new HashSet<>();

    Pit(MineJob job, Vehicle v, Autopilot pilot, Digger digger) {
        super(job.zone(), Quarry.start(v.def.length()) + job.zone().length(), Math.hypot(v.def.width(), v.def.length()) / 2, pilot, digger); // girando, la esquina no puede subirse a la rampa
        shape = Quarry.of(job.zone(), job.depth(), v.def.width(), v.def.length());
        ground = (int) Math.round(job.y());
        measured = job.lane() > 0; // a medias: por la capa que iba
        layer = measured ? job.lane() + 1 : 0;
    }

    /** Solo lo que falta de la capa en la que va: ni la de abajo, ni la rampa, ni las paredes. */
    @Override boolean may(Block b) {
        int c = b.getY() == ground - layer ? shape.at(b.getX(), b.getZ()) : -1;
        return c >= 0 && left.get(c);
    }

    /** Al planear, lo de esta capa ya no está. */
    @Override boolean clears(Block b) { return planning && may(b); }

    @Override boolean cuts(Vehicle v, Autopilot.Shift t) { return false; }

    @Override void pause(Vehicle v) {
        super.pause(v);
        v.aim = null;
    }

    // --- Qué falta ---

    private Block block(World w, int column, int y) { return w.getBlockAt(shape.x(column), y, shape.z(column)); }

    /** Busca lo más alto que sobresale. Cierto cuando ya lo vio todo. */
    private boolean measure(World w) {
        for (int i = 0; i < COLUMNS && cursor < shape.columns(); i++, cursor++) {
            int x = shape.x(cursor), z = shape.z(cursor);
            if (w.isChunkLoaded(x >> 4, z >> 4)) layer = Math.max(-TALL, Math.min(layer, ground - w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING)));
        }
        return cursor >= shape.columns();
    }

    /** Apunta lo que hay que quitar de esta capa. Cierto cuando ya la vio entera; nulo si le falta mundo cargado. */
    private Boolean fill(World w, Vehicle v, Autopilot.Shift t, double power) {
        int y = ground - layer;
        for (int i = 0; i < COLUMNS && cursor < shape.columns(); i++, cursor++) {
            if (skip.get(cursor) || !shape.digs(cursor, layer) || y < w.getMinHeight()) continue;
            if (!w.isChunkLoaded(shape.x(cursor) >> 4, shape.z(cursor) >> 4)) return null;
            Block b = block(w, cursor, y);
            if (b.isEmpty()) continue;
            if (wet(w, b)) leave(v, t, cursor, "wet");
            else if (b.isPassable()) continue;
            else if (digger.untouchable(b, b.getType().getHardness(), power)) leave(v, t, cursor, "hard");
            else left.set(cursor);
        }
        return cursor >= shape.columns();
    }

    /** Si es agua o lava, o si al quitarlo entraría. */
    private static boolean wet(World w, Block b) {
        if (fluid(b)) return true;
        for (BlockFace f : SIDES) {
            int x = b.getX() + f.getModX(), z = b.getZ() + f.getModZ();
            if (w.isChunkLoaded(x >> 4, z >> 4) && fluid(b.getRelative(f))) return true;
        }
        return false;
    }

    private static boolean fluid(Block b) { return !b.isEmpty() && !b.getWorld().getFluidData(b.getLocation()).getFluidType().equals(org.bukkit.Fluid.EMPTY); }

    /** Esa columna se queda como está, de aquí para abajo. */
    private void leave(Vehicle v, Autopilot.Shift t, int column, String why) {
        skip.set(column);
        left.clear(column);
        if (told.add(why)) pilot.tell(t, v, why);
    }

    /** La capa está hecha: a por la de abajo. */
    private void next(Vehicle v) {
        if (layer > 0) pilot.progress(v, layer);
        layer++;
        cursor = 0;
        filled = planned = false;
        left.clear();
        asked.clear();
        bad.clear();
        pause(v);
    }

    // --- Qué alcanza ---

    /** Pasa por los que faltan y alcanza desde ahí, hasta que {@code go} diga que no. */
    private void each(Vehicle v, double x, double y, double z, double slack, IntPredicate go) {
        int by = ground - layer;
        double reach = v.armReach() + 1 - slack, up = by + .5 - y - 1, flat = reach * reach - up * up, own = Math.max(v.def.width(), v.def.length()) / 2 + .4 + slack;
        if (flat <= 0) return;
        int far = (int) Math.ceil(Math.sqrt(flat));
        for (int cx = (int) Math.floor(x) - far; cx <= x + far; cx++) for (int cz = (int) Math.floor(z) - far; cz <= z + far; cz++) {
            double dx = cx + .5 - x, dz = cz + .5 - z, d = dx * dx + dz * dz;
            if (d > flat || by < y && d < own * own) continue;
            int c = shape.at(cx, cz);
            if (c >= 0 && left.get(c) && !go.test(c)) return;
        }
    }

    /** Cuántos alcanza desde ese sitio. */
    private int count(Vehicle v, Flood.Spot s) {
        int[] n = {0};
        each(v, s.x() + .5, s.y(), s.z() + .5, .2, c -> ++n[0] < MOST);
        return n[0];
    }

    /** De lo que alcanza desde donde está, la columna donde más coge por lo que tarda en llevar el brazo hasta ahí desde {@code from}. -1 si no hay. */
    private int pick(Vehicle v, Block from) {
        int[] found = {-1};
        double[] most = {0};
        double fx = from.getX() + .5 - v.x, fz = from.getZ() + .5 - v.z, toward = Math.atan2(fz, fx), out = Math.hypot(fx, fz);
        each(v, v.x, v.y, v.z, 0, c -> {
            int x = shape.x(c), z = shape.z(c);
            double dx = x + .5 - v.x, dz = z + .5 - v.z, turn = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - toward, Math.PI * 2));
            double score = scoop(x, z, v.head().width()) / (BITE + turn * SPIN + Math.abs(Math.hypot(dx, dz) - out));
            if (score > most[0]) {
                most[0] = score;
                found[0] = c;
            }
            return true;
        });
        return found[0];
    }

    /** Cuántos de los que faltan coge una palada ahí. */
    private int scoop(int x, int z, int width) {
        int[] n = {0};
        scooped(x, z, width, c -> n[0]++);
        return n[0];
    }

    private void scooped(int x, int z, int width, IntConsumer to) {
        int half = (width - 1) / 2;
        for (int cx = x - half; cx < x - half + width; cx++) for (int cz = z - half; cz < z - half + width; cz++) {
            int c = shape.at(cx, cz);
            if (c >= 0 && left.get(c)) to.accept(c);
        }
    }

    // --- Ir ---

    @Override int out(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        if (boss == null) return 0;
        SlotType arm = v.armSlot();
        double power = v.module(SlotType.TOOL).stat("hardness", 0);
        if (!filled) {
            v.speed = 0;
            v.status = "searching";
            if (!measured) {
                if (!measure(w)) return 0;
                measured = true;
                cursor = 0;
                return 0;
            }
            if (layer > shape.depth()) { // acabado; en casa lo dice
                pilot.back(v, t);
                return 0;
            }
            Boolean done = fill(w, v, t, power);
            if (done == null) { // hasta ahí llega el mundo cargado
                t.wait = Bukkit.getCurrentTick() + Autopilot.REST;
                cursor = 0;
                left.clear();
                pilot.back(v, t);
                return 0;
            }
            if (!done) return 0;
            filled = true;
        }
        if (left.isEmpty()) {
            next(v);
            return 0;
        }
        if (!planned) {
            v.speed = 0;
            v.status = "searching";
            plan(w, v, t);
            return 0;
        }
        if (path != null) return travel(w, v, t, boss, phase, allowed);
        if (v.aim == null && !aim(w, v, t, boss)) {
            v.speed = 0;
            v.drill = false;
            seek(w, v, t);
            return 0;
        }
        return v.aim == null ? 0 : bite(w, v, t, boss, arm, phase, allowed);
    }

    /** Recorre desde casa el hoyo como quedará sin esta capa. Lo que no alcance desde ningún sitio con vuelta se queda. */
    private void plan(World w, Vehicle v, Autopilot.Shift t) {
        if (flood == null) {
            safe.clear();
            covered.clear();
            flood = route(w, v, new Flood.Spot((int) Math.floor(zone.x()), ground, (int) Math.floor(zone.z())), s -> {
                safe.add(Block.getBlockKey(s.x(), 0, s.z()));
                each(v, s.x() + .5, s.y(), s.z() + .5, .2, c -> {
                    covered.set(c);
                    return true;
                });
                return false;
            });
        }
        planning = true;
        boolean done = flood.step(SPOTS);
        planning = false;
        if (!done) return;
        flood = null;
        planned = true;
        for (int c = left.nextSetBit(0); c >= 0; c = left.nextSetBit(c + 1)) if (!covered.get(c)) far(w, v, t, c);
    }

    /** A eso no llega: un árbol alto se deja sin más; lo demás, con todo lo de debajo. */
    private void far(World w, Vehicle v, Autopilot.Shift t, int column) {
        var type = block(w, column, ground - layer).getType();
        if (Tag.LOGS.isTagged(type) || Tag.LEAVES.isTagged(type)) left.clear(column);
        else leave(v, t, column, "far");
    }

    /** Si desde ese sitio puede cavar y volver. */
    private boolean safe(double x, double z) { return safe.contains(Block.getBlockKey((int) Math.floor(x), 0, (int) Math.floor(z))); }

    /** Elige lo siguiente que alcanza desde donde está. Falso si no hay nada, o si desde ahí se encerraría. */
    private boolean aim(World w, Vehicle v, Autopilot.Shift t, Player boss) {
        if (!safe(v.x, v.z)) return false;
        Block from = last != null ? last : w.getBlockAt((int) Math.floor(v.x), ground - layer, (int) Math.floor(v.z));
        for (int i = 0; i < ASKS; i++) {
            int c = pick(v, from);
            if (c < 0) return false;
            Block b = block(w, c, ground - layer);
            if (b.isEmpty() || b.isPassable()) left.clear(c); // alguien lo quitó, o ya cayó
            else {
                // La palada entera antes de darla: si topa con uno protegido, se pierde lo que tiene al lado
                scooped(b.getX(), b.getZ(), v.head().width(), n -> {
                    if (asked.get(n)) return;
                    asked.set(n);
                    if (!Protection.canBreak(boss, block(w, n, ground - layer))) leave(v, t, n, "protected");
                });
                if (!left.get(c)) continue;
                v.aim = last = b;
                v.aimFace = BlockFace.UP;
                aimed = Bukkit.getCurrentTick();
                return true;
            }
        }
        return true; // sigue en el próximo tick
    }

    /** Una palada donde apunta. */
    private int bite(World w, Vehicle v, Autopilot.Shift t, Player boss, SlotType arm, int phase, int allowed) {
        v.speed = 0;
        v.drill = true;
        if (phase < v.retryAt) return 0;
        if (!v.body.aimed()) {
            v.status = "on";
            if (Bukkit.getCurrentTick() - aimed > LATE) { // el brazo no llega a ese
                left.clear(shape.at(v.aim.getX(), v.aim.getZ()));
                v.aim = null;
            }
            return 0;
        }
        v.status = "on";
        int broken = digger.dig(w, v, boss, arm, phase, allowed);
        switch (v.status) {
            case "digging" -> { }
            case "full", "no_energy" -> pilot.back(v, t);
            default -> {
                String why = v.status.equals("protected") ? "protected" : v.status.equals("stuck") ? "hard" : null;
                for (Block b : Digger.volume(w, v, v.head())) {
                    if (!may(b)) continue;
                    int c = shape.at(b.getX(), b.getZ());
                    if (b.isEmpty() || b.isPassable()) left.clear(c);
                    else if (why != null) leave(v, t, c, why);
                }
                left.clear(shape.at(v.aim.getX(), v.aim.getZ()));
                v.aim = null;
                v.retryAt = 0;
                stuck = 0;
                aim(w, v, t, boss); // sin perder un tick
            }
        }
        return broken;
    }

    /** Bloques por segundo, contando el viaje. */
    private static double worth(double blocks, double far) { return blocks / (blocks / DIGS + far / WALKS + TURNS); }

    /** Busca el sitio que más rinde, hasta donde ni el mejor compensaría ya el viaje. */
    private void seek(World w, Vehicle v, Autopilot.Shift t) {
        v.status = "searching";
        if (flood == null) {
            double most = Math.min(MOST, left.cardinality());
            best = 0;
            goal = null;
            flood = route(w, v, s -> {
                double far = flood.cost(), score = safe(s.x(), s.z()) && !bad.contains(Block.getBlockKey(s.x(), 0, s.z())) ? worth(count(v, s), far) : 0;
                if (score > best) {
                    best = score;
                    goal = s;
                }
                return best >= worth(most, far);
            });
        }
        if (!flood.step(SPOTS)) return;
        path = goal == null ? null : flood.path(goal);
        flood = null;
        at = 0;
        if (path == null) {
            for (int c = left.nextSetBit(0); c >= 0; c = left.nextSetBit(c + 1)) far(w, v, t, c);
        } else if (path.isEmpty()) { // es aquí: se centra, y si ni así alcanza, no vale
            if (Math.abs(v.x - goal.x() - .5) + Math.abs(v.z - goal.z() - .5) > .1) path = List.of(goal);
            else {
                bad.add(Block.getBlockKey(goal.x(), 0, goal.z()));
                path = null;
            }
        }
    }

    private int travel(World w, Vehicle v, Autopilot.Shift t, Player boss, int phase, int allowed) {
        int broken = advance(w, v, t, boss, phase, allowed);
        if (state == State.ARRIVED) forget();
        else if (state == State.BLOCKED) avoid();
        return broken;
    }
}
