package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.FluidHandler;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import com.sack.rpgroll.vehicles.drive.Mover;
import com.sack.rpgroll.vehicles.drive.Rails;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.List;

/** Transporte: volcar la bodega, llenar y vaciar el depósito, tirar de otro vehículo con enganche o cable, y subir la plataforma. */
final class Hauler {
    /** Ticks entre dos bombeos; un cubo; el hueco entre dos vehículos enganchados, a cuánto se enganchan, lo más que dobla y cuánto se endereza por bloque reculado. */
    private static final int PUMP_EVERY = 10, BUCKET = 1000;
    private static final double GAP = .6, NEAR = 2.5, FOLD = 70, STRAIGHTEN = .5;
    /** Los más que tira uno detrás de otro. */
    private static final int LONGEST = 6;

    private final VehicleService service;
    private final UtilitiesApi api;

    Hauler(VehicleService service, UtilitiesApi api) {
        this.service = service;
        this.api = api;
    }

    /** Un punto detrás (o delante, según la ranura), a {@code extra} bloques de la máquina. */
    static Location tail(World w, Vehicle v, SlotType at, double extra) {
        double rad = Math.toRadians(v.yaw + v.def.slots().get(at).yaw()), far = v.def.length() / 2 + extra;
        return new Location(w, v.x - Math.sin(rad) * far, v.y + .3, v.z + Math.cos(rad) * far);
    }

    // --- Volcar ---

    /** Suelta una pila de la bodega cada poco: en la máquina, el cofre o el suelo que tenga detrás. Vacía, se apaga sola. */
    void dump(World w, Vehicle v, Player p, SlotType at, int now) {
        if (now < v.retryAt) return;
        v.status = "dumping";
        Work work = v.module(at).work();
        if (now % Math.max(1, (int) Math.round(20 / Math.max(.1, v.module(at).stat("rate", 1)))) != 0) return;
        int from = -1;
        for (int i = v.plant() ? v.inputs() : 0; i < v.cargo().size() && from < 0; i++) { // de una planta, solo lo hecho
            ItemStack s = v.cargo().get(i);
            if (!s.isEmpty() && !Boxes.lifted(s) && (work.only().empty() || work.only().has(s.getType()))) from = i;
        }
        if (from < 0) {
            v.drill = false;
            Arms.note(v, now, "dumped");
            return;
        }
        Location to = tail(w, v, at, .8);
        if (!w.isChunkLoaded(to.getBlockX() >> 4, to.getBlockZ() >> 4)) return;
        Vehicle other = at(v, to);
        Container box = null;
        for (int down = 0; other == null && box == null && down <= 2; down++) {
            Block b = to.getBlock().getRelative(0, -down, 0);
            box = service.arms().box(b);
            if (!b.isPassable()) break;
        }
        if (other != null && !service.arms().allows(p, other) || box != null && !box.getBlock().equals(v.opened) && !Arms.opens(p, box)) {
            v.drill = false;
            Arms.note(v, now, "locked");
            return;
        }
        v.opened = box == null ? null : box.getBlock();
        if (other != null && other.plant()) { // a una planta, lo primero que le sirva
            for (int i = from; i < v.cargo().size(); i++) {
                ItemStack s = v.cargo().get(i);
                if (s.isEmpty() || Boxes.lifted(s) || !work.only().empty() && !work.only().has(s.getType()) || other.cargo().insert(s, true) == 0) continue;
                from = i;
                break;
            }
        }
        ItemStack s = v.cargo().get(from).clone();
        int in = s.getAmount();
        if (other != null) in = other.cargo().insert(s, false);
        else if (box != null) in -= box.getInventory().addItem(s.clone()).values().stream().mapToInt(ItemStack::getAmount).sum();
        else w.dropItem(to, s, i -> i.setVelocity(new Vector()));
        if (in == 0) {
            v.status = "no_room";
            v.retryAt = now + 20;
            return;
        }
        v.cargo().extract(from, in, false);
        if (other != null) service.changed(other);
        service.placed(v);
        w.playSound(to, Sound.BLOCK_GRAVEL_PLACE, 1, .6f);
    }

    /** El vehículo que ocupa ese punto, o null. */
    Vehicle at(Vehicle self, Location l) {
        for (Vehicle o : service.all()) {
            if (o == self || o.body == null || !l.getWorld().getName().equals(o.world) || Math.abs(o.y - l.getY()) > 3) continue;
            double rad = Math.toRadians(o.yaw), dx = l.getX() - o.x, dz = l.getZ() - o.z;
            double along = -Math.sin(rad) * dx + Math.cos(rad) * dz, across = Math.cos(rad) * dx + Math.sin(rad) * dz;
            if (Math.abs(along) <= o.def.length() / 2 + .3 && Math.abs(across) <= o.def.width() / 2 + .3) return o;
        }
        return null;
    }

    // --- Líquidos ---

    /** Llena el depósito con el de una máquina o el líquido que tenga detrás, o lo vacía en una máquina. */
    void pump(World w, Vehicle v, Player p, SlotType at, int now) {
        boolean product = v.option(Vehicle.PUMP_OUT) && v.plant() && v.madeMb > 0; // de una planta sale antes lo hecho
        if (product) v.swapTanks();
        try {
            move(w, v, p, at, now);
        } finally {
            if (product) v.swapTanks();
        }
    }

    private void move(World w, Vehicle v, Player p, SlotType at, int now) {
        boolean out = v.option(Vehicle.PUMP_OUT);
        if (now % PUMP_EVERY != 0) return;
        ModuleDef tool = v.module(at);
        long most = Math.round(tool.stat("rate", 1) * BUCKET * PUMP_EVERY / 20), cost = (long) tool.stat("drain", 0) * PUMP_EVERY;
        if (out ? v.mB == 0 : v.mB >= v.tank()) {
            v.status = out ? "tank_empty" : v.tank() == 0 ? "no_tank" : "tank_full";
            return;
        }
        if (v.energy < cost) {
            v.status = "no_energy";
            return;
        }
        long moved = 0;
        boolean denied = false;
        for (int i = 0; i < 6 && moved == 0; i++) { // a uno y a dos bloques; a su altura, por debajo y por encima
            Location l = tail(w, v, at, i < 3 ? .7 : 1.7).add(0, new int[] {0, -1, 1}[i % 3], 0);
            if (!w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            Vehicle o = at(v, l);
            if (o != null && o.tank() > 0) { // de una cisterna a otra máquina, o al revés
                if (!service.arms().allows(p, o)) denied = true;
                else moved = out ? pass(v, o, most) : pass(o, v, most);
                if (moved > 0) service.changed(o);
                continue;
            }
            DeviceView d = api.deviceAt(l.getBlock()).orElse(null);
            if (d == null || d.fluids().size() == 0) continue;
            if (!d.owner().equals(p.getUniqueId()) && !api.trusts(d.owner(), p.getUniqueId()) && !p.hasPermission("rpgvehicles.admin")) denied = true;
            else moved = out ? pour(v, d, most) : draw(v, d, most);
        }
        if (moved == 0 && !out) moved = suck(w, v, p, at, false);
        if (moved == 0) {
            v.status = denied ? "locked" : out ? "no_device" : "no_source";
            return;
        }
        v.energy -= cost;
        v.status = out ? "pumping_out" : "pumping_in";
        w.playSound(v.body.root().getLocation(), out ? Sound.ITEM_BUCKET_EMPTY : Sound.ITEM_BUCKET_FILL, .5f, .7f);
        if (v.mB == 0) v.fluid = null;
        service.placed(v);
    }

    private static long pass(Vehicle from, Vehicle to, long most) {
        if (from.mB == 0 || to.fluid != null && !to.fluid.equals(from.fluid)) return 0;
        long n = Math.min(most, Math.min(from.mB, to.tank() - to.mB));
        if (n <= 0) return 0;
        to.fluid = from.fluid;
        to.mB += n;
        from.mB -= n;
        if (from.mB == 0) from.fluid = null;
        return n;
    }

    private long pour(Vehicle v, DeviceView d, long most) {
        long n = d.fluids().fill(v.fluid, Math.min(most, v.mB), false);
        v.mB -= n;
        if (n > 0) both(d);
        return n;
    }

    private long draw(Vehicle v, DeviceView d, long most) {
        FluidHandler f = d.fluids();
        for (int i = 0; i < f.size(); i++) {
            if (f.role(i) == FluidRole.INPUT || f.fluid(i) == null || v.fluid != null && !v.fluid.equals(f.fluid(i))) continue;
            String fluid = f.fluid(i);
            long n = f.drain(i, Math.min(most, v.tank() - v.mB), false);
            if (n == 0) continue;
            v.fluid = fluid;
            v.mB += n;
            both(d);
            return n;
        }
        return 0;
    }

    /** El depósito y el vehículo se guardan en la misma transacción. */
    private void both(DeviceView d) {
        d.markDirty();
        api.storage().moved(d);
    }

    /** Un cubo de una fuente del mundo, de hasta cuatro bloques por debajo. {@code auto}: la toma de una planta, que solo coge lo que gasta. */
    long suck(World w, Vehicle v, Player p, SlotType at, boolean auto) {
        if (v.tank() - v.mB < BUCKET) return 0;
        Block c = tail(w, v, at, 1.2).getBlock();
        for (int y = 0; y >= -4; y--) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (!w.isChunkLoaded(c.getX() + x >> 4, c.getZ() + z >> 4) || c.getY() + y < w.getMinHeight()) continue;
            Block b = c.getRelative(x, y, z);
            if (!b.isLiquid() || !(b.getBlockData() instanceof Levelled l) || l.getLevel() != 0) continue;
            Material type = b.getType();
            String fluid = api.fluidOf(type).orElse(null);
            if (fluid == null || v.fluid != null && !v.fluid.equals(fluid) || auto && (v.refused.contains(b) || !service.processor().drinks(v, fluid))) continue;
            service.settle(b.getChunk());
            if (b.getType() != type) continue;
            if (!v.granted.contains(b)) {
                if (p == null) continue;
                boolean ok = Protection.canBreak(p, b);
                if (auto) (ok ? v.granted : v.refused).add(b);
                if (!ok) continue;
            }
            b.setType(Material.AIR); // con física: el agua infinita se rellena sola
            v.fluid = fluid;
            v.mB += BUCKET;
            if (type != Material.WATER) service.dug(v, b, type.name(), List.of());
            return BUCKET;
        }
        return 0;
    }

    // --- Plataforma ---

    /** Lo que sube por movimiento, cada dos ticks: así la plataforma y el asiento van a la vez en la pantalla. */
    private static final double RISE = .16;

    /** Mantener Espacio sube; mirando abajo, baja. Sin piloto baja sola. Devuelve si se movió. */
    boolean raise(World w, Vehicle v, Player p, Input in, Work work, SlotType at) {
        boolean fits = work != null && work.type() == Work.Type.PLATFORM;
        int way = p == null || !fits ? -1 : in == null || !in.isJump() ? 0 : p.getPitch() > 35 ? -1 : 1;
        if (way == 0) return false;
        if (Bukkit.getCurrentTick() % 2 != 0) return true;
        double before = v.raised, most = fits ? work.boom() * v.def.slots().get(at).scale() : 0;
        long cost = p == null ? 0 : (long) v.module(at).stat("drain", 0) * 2;
        if (way > 0 && v.energy < cost) return false;
        v.raised = Math.max(0, way > 0 ? Math.min(most, before + RISE) : before - RISE);
        if (way > 0 && !Mover.free(w, v, v.x, v.y, v.z)) v.raised = before;
        if (v.raised == before) return false;
        if (way > 0) v.energy -= cost;
        v.body.raise();
        return true;
    }

    // --- Cabrestante ---

    /** Echa el cable a la máquina que mira el piloto, o a un bloque para sacarse a sí mismo; otra vez, lo suelta. */
    void winch(World w, Vehicle v, Player p, SlotType at, int now) {
        if (v.reeled != null) {
            slack(v);
            Arms.note(v, now, "unhitched");
            return;
        }
        double most = v.module(at).work().boom();
        Location eye = p.getEyeLocation();
        var hit = w.rayTrace(eye, eye.getDirection(), most, FluidCollisionMode.NEVER, true, .3, e -> service.of(e) != null && service.of(e) != v);
        Vehicle o = hit == null || hit.getHitEntity() == null ? null : service.of(hit.getHitEntity());
        String no = hit == null ? "aim" : o == null ? v.tow != null || v.towedBy != null ? "busy" : null : !service.arms().allows(p, o) ? "locked"
                : o.auto || o.body.pilot() != null || o.towedBy != null || o.tow != null || o.hungBy != null || o.reeledBy != null || o.def.fixed() || o.def.rails() ? "busy" : null;
        if (no != null) {
            Arms.note(v, now, no);
            return;
        }
        v.anchor = o == null ? hit.getHitBlock() : null;
        v.reeled = o == null ? v : o;
        if (o != null) o.reeledBy = v;
        v.reelStuck = 0;
        w.playSound(v.body.root().getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1, .6f);
    }

    /** Recoge cable un tick. */
    void reel(World w, Vehicle v, Player p, int now) {
        Vehicle o = v.reeled;
        SlotType at = null;
        for (SlotType t : new SlotType[] {SlotType.FRONT, SlotType.REAR}) if (v.module(t) != null && v.module(t).work().type() == Work.Type.WINCH) at = t;
        double tx = o == v ? v.anchor.getX() + .5 : v.x, tz = o == v ? v.anchor.getZ() + .5 : v.z, d = Math.hypot(tx - o.x, tz - o.z);
        if (p == null || at == null || o.body == null || !w.getName().equals(o.world) || d > v.module(at).work().boom() + 6) {
            slack(v);
            return;
        }
        long cost = (long) v.module(at).stat("drain", 0);
        double near = o == v ? v.def.length() / 2 + 1 : (v.def.length() + o.def.length()) / 2 + GAP + .4;
        if (d <= near || v.energy < cost) {
            slack(v);
            Arms.note(v, now, d <= near ? "reeled" : "no_energy");
            return;
        }
        double ox = o.x, oy = o.y, oz = o.z;
        boolean ok = Mover.reel(w, o, tx, tz, Math.min(.4, v.module(at).stat("rate", 1) / 20));
        v.energy -= cost;
        v.reelStuck = ok && Math.abs(o.x - ox) + Math.abs(o.y - oy) + Math.abs(o.z - oz) > .005 ? 0 : v.reelStuck + 1;
        if (v.reelStuck > 40) {
            slack(v);
            Arms.note(v, now, "tow_stuck");
            return;
        }
        v.status = "winching";
        v.noteUntil = now + 2;
        o.pulled += Math.hypot(o.x - ox, o.z - oz);
        o.awake = true;
        o.lastUsed = System.currentTimeMillis();
        service.changed(o);
        if (now % 6 == 0) w.playSound(v.body.root().getLocation(), Sound.BLOCK_CHAIN_STEP, .8f, .7f);
    }

    /** Suelta el cable, el suyo y el que tiren de él. */
    static void slack(Vehicle v) {
        if (v.reeledBy != null) {
            Vehicle by = v.reeledBy;
            v.reeledBy = null;
            slack(by);
        }
        if (v.reeled != null) {
            v.reeled.reeledBy = null;
            v.reeled.awake = true;
        }
        v.reeled = null;
        v.anchor = null;
    }

    // --- Remolque ---

    /** Engancha el vehículo que tenga detrás, o suelta el que lleve. */
    void hitch(World w, Vehicle v, Player p, SlotType at, int now) {
        if (v.tow != null) {
            unhook(v);
            Arms.note(v, now, "unhitched");
            w.playSound(v.body.root().getLocation(), Sound.BLOCK_CHAIN_BREAK, 1, .8f);
            return;
        }
        Location l = tail(w, v, at, 0);
        Vehicle best = null;
        double near = NEAR;
        boolean denied = false;
        for (Vehicle o : service.all()) {
            if (o == v || o.body == null || o.auto || !w.getName().equals(o.world) || o.towedBy != null || o.hungBy != null || o.reeledBy != null || o.def.fixed() || o.speed != 0 || o.def.rails() != v.def.rails()
                    || Math.abs(o.y - v.y) > 1.5 || o.body.pilot() != null || head(v) == o) continue;
            double d = Math.min(end(o, l, 1), end(o, l, -1));
            if (d >= near) continue;
            if (!service.arms().allows(p, o)) {
                denied = true;
                continue;
            }
            near = d;
            best = o;
        }
        int length = 1;
        for (Vehicle o = v; o.towedBy != null; o = o.towedBy) length++;
        for (Vehicle o = best; o != null; o = o.tow) length++;
        if (best == null || length > LONGEST) {
            Arms.note(v, now, best != null ? "tow_long" : denied ? "locked" : "no_tow");
            return;
        }
        best.towFlip = end(best, l, -1) < end(best, l, 1);
        best.towedBy = v;
        v.tow = best;
        w.playSound(l, Sound.BLOCK_CHAIN_PLACE, 1, .7f);
        Arms.note(v, now, "hitched");
    }

    /** El que va delante de todos. */
    private static Vehicle head(Vehicle v) {
        while (v.towedBy != null) v = v.towedBy;
        return v;
    }

    /** De ese punto al morro ({@code way} 1) o a la cola (-1) de un vehículo. */
    private static double end(Vehicle o, Location l, int way) {
        double rad = Math.toRadians(o.yaw), far = o.def.length() / 2 * way;
        return Math.hypot(o.x - Math.sin(rad) * far - l.getX(), o.z + Math.cos(rad) * far - l.getZ());
    }

    static void unhook(Vehicle v) {
        if (v.tow != null) v.tow.towedBy = null;
        v.tow = null;
    }

    /** Lo suelta por delante y por detrás. */
    static void free(Vehicle v) {
        unhook(v);
        if (v.towedBy != null) unhook(v.towedBy);
    }

    /** Lleva al enganchado detrás de {@code v}, que ya se movió. Falso si no cabe: entonces {@code v} tampoco puede moverse. */
    boolean pull(World w, Vehicle v) {
        Vehicle o = v.tow;
        double want = v.def.length() / 2 + o.def.length() / 2 + GAP;
        if (o.body == null || !w.getName().equals(o.world) || Math.hypot(v.x - o.x, v.z - o.z) > want + 3 || Math.abs(v.y - o.y) > 4) {
            unhook(v);
            return true;
        }
        double ox = o.x, oz = o.z;
        float before = o.yaw;
        boolean ok = v.def.rails() ? along(w, v, o, want) : behind(w, v, o);
        if (ox != o.x || oz != o.z || before != o.yaw) {
            double rad = Math.toRadians(o.yaw);
            o.pulled += -Math.sin(rad) * (o.x - ox) + Math.cos(rad) * (o.z - oz);
            o.awake = true;
            o.lastUsed = System.currentTimeMillis();
            service.changed(o);
        }
        return ok;
    }

    private static boolean along(World w, Vehicle v, Vehicle o, double want) {
        double off = Math.hypot(v.x - o.x, v.z - o.z) - want, rad = Math.toRadians(o.yaw);
        if (Math.abs(off) < .01) return true;
        int ahead = -Math.sin(rad) * (v.x - o.x) + Math.cos(rad) * (v.z - o.z) >= 0 ? 1 : -1;
        return Math.abs(off) - Rails.move(w, o, off * ahead) < 1;
    }

    private static boolean behind(World w, Vehicle v, Vehicle o) {
        double back = Math.toRadians(v.yaw + 180), hx = v.x - Math.sin(back) * (v.def.length() / 2 + GAP / 2), hz = v.z + Math.cos(back) * (v.def.length() / 2 + GAP / 2);
        double dx = o.x - hx, dz = o.z - hz, to = Math.hypot(dx, dz) < .01 ? v.yaw + 180 : Math.toDegrees(Math.atan2(-dx, dz));
        double fold = ArmMath.off(v.yaw + 180, to), speed = head(v).speed;
        // Marcha atrás un remolque de verdad se cierra en tijera: aquí se va poniendo recto, que se conduce sin pelear
        if (speed < 0) fold = ArmMath.off(v.yaw + 180, o.yaw + (o.towFlip ? 0 : 180)) * Math.max(0, 1 + speed / 20 * STRAIGHTEN);
        to = v.yaw + 180 + Math.clamp(fold, -FOLD, FOLD);
        double rad = Math.toRadians(to), far = o.def.length() / 2 + GAP / 2, x = hx - Math.sin(rad) * far, z = hz + Math.cos(rad) * far;
        float yaw = (float) ((to + (o.towFlip ? 0 : 180)) % 360), old = o.yaw;
        if (Math.hypot(x - o.x, z - o.z) < 1e-4 && Math.abs(ArmMath.off(old, yaw)) < .01) return true;
        boolean stuck = !Mover.free(w, o, o.x, o.y, o.z);
        o.yaw = yaw;
        for (double up = 0; up <= 1; up += .5) {
            if (up > 0 && o.fall != 0 || !stuck && !Mover.free(w, o, x, o.y + up, z)) continue;
            o.x = x;
            o.y += up;
            o.z = z;
            return true;
        }
        o.yaw = old;
        return false;
    }
}
