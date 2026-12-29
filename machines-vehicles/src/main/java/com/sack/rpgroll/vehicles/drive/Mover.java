package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Mueve un vehículo por el mundo: choques, escalones de un bloque y caída. */
public final class Mover {
    private Mover() {}

    /**
     * @param look  hacia dónde mira el piloto si gira con la mirada; NaN = con A y D
     * @param climb el escalón más alto que sube, en bloques
     * @return lo que avanzó, con signo
     */
    public static double drive(World w, Vehicle v, int throttle, int steer, float look, double climb) {
        if (v.def.fixed()) {
            settle(w, v);
            return 0;
        }
        double most = v.maxSpeed();
        if (v.speed > SLOW && !ahead(w, v)) most = SLOW; // el mundo aún no está: se llega despacio, no de golpe
        v.speed = DriveMath.speed(v.speed, throttle, most, v.def.reverse(), v.acceleration());
        if (v.def.rails()) {
            double want = v.speed / 20, got = Rails.move(w, v, want) * Math.signum(want);
            if (Math.abs(got) < Math.abs(want) - 1e-6) v.speed = 0;
            settle(w, v);
            return got;
        }
        double turn = Float.isNaN(look) ? DriveMath.turn(v.speed, steer, v.turn(), v.turnsInPlace())
                : DriveMath.turnTo(v.speed, v.yaw, look, v.turn(), v.turnsInPlace());
        if (turn != 0) { // si al girar se clava en una pared, no gira; si ya estaba clavado, que pueda salir
            float before = v.yaw;
            v.yaw = (float) ((v.yaw + turn) % 360);
            if (!free(w, v, v.x, v.y, v.z)) {
                float after = v.yaw;
                v.yaw = before;
                if (!free(w, v, v.x, v.y, v.z)) v.yaw = after;
            }
        }
        double rad = Math.toRadians(v.yaw), step = v.speed / 20, dx = -Math.sin(rad) * step, dz = Math.cos(rad) * step;
        double ox = v.x, oz = v.z;
        if (step != 0 && !go(w, v, dx, dz, climb) && !go(w, v, dx, 0, climb) && !go(w, v, 0, dz, climb)) v.speed = 0;
        settle(w, v);
        return Math.hypot(v.x - ox, v.z - oz) * Math.signum(v.speed);
    }

    private static final double SLOW = 6;

    /** Si está cargado lo que va a pisar en lo que tarda en frenar. */
    private static boolean ahead(World w, Vehicle v) {
        double rad = Math.toRadians(v.yaw), far = v.def.length() / 2 + 2 + (v.speed * v.speed - SLOW * SLOW) / (2 * v.acceleration());
        for (double d = Math.min(far, 8); ; d = Math.min(far, d + 12)) {
            if (!w.isChunkLoaded((int) Math.floor(v.x - Math.sin(rad) * d) >> 4, (int) Math.floor(v.z + Math.cos(rad) * d) >> 4)) return false;
            if (d >= far) return true;
        }
    }

    /** Lo deja caer si no tiene suelo. */
    private static void settle(World w, Vehicle v) {
        if (supported(w, v)) {
            v.fall = 0;
        } else {
            v.fall = Math.max(-1.5, v.fall - .08);
            double fall = v.fall;
            while (fall < -1e-3 && !free(w, v, v.x, v.y + fall, v.z)) fall /= 2;
            v.y = Math.max(w.getMinHeight() - 8, v.y + fall);
        }
    }

    public static boolean supported(World w, Vehicle v) {
        return v.def.rails() && Rails.under(w, v) != null || !free(w, v, v.x, v.y - .05, v.z);
    }

    private static boolean go(World w, Vehicle v, double dx, double dz, double climb) {
        if (Math.abs(dx) + Math.abs(dz) < 1e-6) return false;
        for (double up = 0; up <= climb; up += .5) {
            if (up > 0 && (v.fall != 0 || !free(w, v, v.x, v.y + up, v.z))) return false;
            if (free(w, v, v.x + dx, v.y + up, v.z + dz)) {
                v.x += dx;
                v.y += up;
                v.z += dz;
                return true;
            }
        }
        return false;
    }

    /** Si el cuerpo cabe ahí: tres cajas a lo largo, para que girar no lo agrande. Un chunk sin cargar es una pared. */
    public static boolean free(World w, Vehicle v, double x, double y, double z) {
        double rad = Math.toRadians(v.yaw), fx = -Math.sin(rad), fz = Math.cos(rad);
        if (v.def.legs() > 0) return arch(w, v, x, y, z);
        double half = v.def.width() / 2, reach = Math.max(0, v.def.length() / 2 - half);
        for (int i = -1; i <= 1; i++) {
            double cx = x + fx * reach * i, cz = z + fz * reach * i;
            for (int a = -1; a <= 1; a += 2) {
                for (int b = -1; b <= 1; b += 2) {
                    if (!w.isChunkLoaded((int) Math.floor(cx + a * half) >> 4, (int) Math.floor(cz + b * half) >> 4)) return false;
                }
            }
            if (w.hasCollisionsIn(new BoundingBox(cx - half, y + .02, cz - half, cx + half, y + v.def.height() + v.raised, cz + half))) return false;
        }
        return true;
    }

    /** Si cabría ahí mirando hacia {@code yaw}. */
    private static boolean free(World w, Vehicle v, double x, double y, double z, float yaw) {
        float was = v.yaw;
        v.yaw = yaw;
        boolean ok = free(w, v, x, y, z);
        v.yaw = was;
        return ok;
    }

    /** Lo lleva a ese sitio y a ese ángulo, subiendo como mucho {@code climb}. Falso, y no se mueve, si no cabe. */
    public static boolean to(World w, Vehicle v, double x, double z, float yaw, double climb) {
        for (double up = 0; up <= climb; up += .5) {
            if (up > 0 && (v.fall != 0 || !free(w, v, v.x, v.y + up, v.z))) return false;
            if (!free(w, v, x, v.y + up, z, yaw)) continue;
            v.x = x;
            v.y += up;
            v.z = z;
            v.yaw = yaw;
            settle(w, v);
            return true;
        }
        settle(w, v);
        return false;
    }

    /** Si ahí el suelo está más de un bloque por debajo: bajaría, pero no podría volver a subir. */
    public static boolean hole(World w, Vehicle v, double x, double z, float yaw) {
        return v.fall == 0 && free(w, v, x, v.y, z, yaw) && free(w, v, x, v.y - .6, z, yaw) && free(w, v, x, v.y - 1.1, z, yaw);
    }

    /** Los bloques que no lo dejan estar ahí. */
    public static List<Block> touching(World w, Vehicle v, double x, double y, double z, float yaw) {
        double rad = Math.toRadians(yaw), half = v.def.width() / 2, reach = Math.max(0, v.def.length() / 2 - half);
        Set<Block> out = new LinkedHashSet<>();
        for (int i = -1; i <= 1; i++) {
            double cx = x - Math.sin(rad) * reach * i, cz = z + Math.cos(rad) * reach * i;
            for (int bx = (int) Math.floor(cx - half); bx <= Math.floor(cx + half); bx++) for (int bz = (int) Math.floor(cz - half); bz <= Math.floor(cz + half); bz++) {
                if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
                for (int by = (int) Math.floor(y + .02); by <= Math.floor(y + v.def.height()); by++) {
                    Block b = w.getBlockAt(bx, by, bz);
                    if (!b.isPassable()) out.add(b);
                }
            }
        }
        return new ArrayList<>(out);
    }

    /** Un pórtico solo choca con las patas y con el puente. */
    private static boolean arch(World w, Vehicle v, double x, double y, double z) {
        boolean across = Math.abs(Math.sin(Math.toRadians(v.yaw))) > .5; // solo se coloca recto
        double a = (across ? v.def.length() : v.def.width()) / 2, b = (across ? v.def.width() : v.def.length()) / 2, top = y + v.def.height();
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
            double px = x + i * a, pz = z + j * b;
            if (!w.isChunkLoaded((int) Math.floor(px) >> 4, (int) Math.floor(pz) >> 4)
                    || w.hasCollisionsIn(BoundingBox.of(new Vector(px, y + .02, pz), new Vector(px - i * v.def.legs(), top, pz - j * v.def.legs())))) return false;
        }
        return !w.hasCollisionsIn(new BoundingBox(x - a, top - 1, z - b, x + a, top, z + b));
    }

    /** Un tick de cabrestante: arrastra hacia ese punto; contra una pared, lo sube por ella. Falso si no se mueve. */
    public static boolean reel(World w, Vehicle v, double tx, double tz, double speed) {
        double dx = tx - v.x, dz = tz - v.z, d = Math.hypot(dx, dz);
        if (d < 1e-3) return false;
        v.fall = 0;
        if (go(w, v, dx / d * speed, dz / d * speed, 1)) {
            settle(w, v);
            return true;
        }
        if (!free(w, v, v.x, v.y + speed, v.z)) return false;
        v.y += speed;
        return true;
    }

    /** Inclinación en grados según el suelo de delante y el de detrás. */
    public static float slope(World w, Vehicle v) {
        if (v.def.fixed() || v.hungBy != null || v.raised > 0) return 0;
        Rails.Track t = v.def.rails() ? Rails.under(w, v) : null;
        if (t != null) {
            double yaw = Math.toRadians(v.yaw), way = -Math.sin(yaw) * (t.bx() - t.ax()) + Math.cos(yaw) * (t.bz() - t.az());
            return (float) -Math.toDegrees(Math.atan2((t.by() - t.ay()) * Math.signum(way), t.length()));
        }
        double rad = Math.toRadians(v.yaw), at = v.def.length() * .385, fx = -Math.sin(rad) * at, fz = Math.cos(rad) * at;
        double up = ground(w, v, fx, fz) - ground(w, v, -fx, -fz);
        return (float) -Math.toDegrees(Math.atan2(Math.clamp(up, -1.2, 1.2), at * 2));
    }

    private static double ground(World w, Vehicle v, double dx, double dz) {
        Location from = new Location(w, v.x + dx, v.y + 1.05, v.z + dz);
        if (!w.isChunkLoaded(from.getBlockX() >> 4, from.getBlockZ() >> 4)) return v.y;
        var hit = w.rayTraceBlocks(from, new Vector(0, -1, 0), 2.1, FluidCollisionMode.NEVER, true);
        return hit == null ? v.y - 1.05 : hit.getHitPosition().getY();
    }
}
