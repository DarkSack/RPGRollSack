package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Rail;

/** Mueve por las vías del juego lo que solo anda sobre ellas: de un borde del bloque al otro, con sus curvas y cuestas. */
public final class Rails {
    /** Un raíl como un segmento: de dónde a dónde va, en coordenadas del mundo. */
    public record Track(double ax, double ay, double az, double bx, double by, double bz) {
        Track turned() { return new Track(bx, by, bz, ax, ay, az); }
        double length() { return Math.hypot(bx - ax, bz - az); }
    }

    private Rails() {}

    /** Los dos extremos de un raíl, por la forma que tiene. */
    public static Track track(int x, int y, int z, Rail.Shape shape) {
        double[] n = {.5, 0, 0}, s = {.5, 0, 1}, w = {0, 0, .5}, e = {1, 0, .5};
        double[][] ends = switch (shape) {
            case NORTH_SOUTH -> new double[][] {n, s};
            case EAST_WEST -> new double[][] {w, e};
            case ASCENDING_NORTH -> new double[][] {{.5, 1, 0}, s};
            case ASCENDING_SOUTH -> new double[][] {n, {.5, 1, 1}};
            case ASCENDING_WEST -> new double[][] {{0, 1, .5}, e};
            case ASCENDING_EAST -> new double[][] {w, {1, 1, .5}};
            case NORTH_EAST -> new double[][] {n, e};
            case NORTH_WEST -> new double[][] {n, w};
            case SOUTH_EAST -> new double[][] {s, e};
            case SOUTH_WEST -> new double[][] {s, w};
        };
        return new Track(x + ends[0][0], y + ends[0][1], z + ends[0][2], x + ends[1][0], y + ends[1][1], z + ends[1][2]);
    }

    /** El raíl de ese bloque, o null. */
    public static Track at(World w, int x, int y, int z) {
        if (y < w.getMinHeight() || y >= w.getMaxHeight() || !w.isChunkLoaded(x >> 4, z >> 4)) return null;
        return w.getBlockAt(x, y, z).getBlockData() instanceof Rail r ? track(x, y, z, r.getShape()) : null;
    }

    /** El raíl sobre el que está, o null si no está en la vía. */
    public static Track under(World w, Vehicle v) {
        int x = (int) Math.floor(v.x), z = (int) Math.floor(v.z), y = (int) Math.floor(v.y + .01);
        Track t = at(w, x, y, z);
        return t != null ? t : at(w, x, y - 1, z);
    }

    /** Avanza {@code dist} bloques por la vía, hacia delante o hacia atrás. Devuelve lo que pudo, sin signo. */
    public static double move(World w, Vehicle v, double dist) {
        Track t = under(w, v);
        if (t == null || dist == 0) return 0;
        int way = dist < 0 ? -1 : 1;
        double rad = Math.toRadians(v.yaw), left = Math.abs(dist), done = 0;
        if ((-Math.sin(rad) * (t.bx - t.ax) + Math.cos(rad) * (t.bz - t.az)) * way < 0) t = t.turned();
        double len = t.length(), at = Math.clamp(((v.x - t.ax) * (t.bx - t.ax) + (v.z - t.az) * (t.bz - t.az)) / len, 0, len);
        while (at + left > len) {
            Track next = next(w, v, t);
            if (next == null) {
                left = Math.max(0, len - .01 - at);
                put(v, t, Math.max(at, len - .01), way);
                return done + left;
            }
            done += len - at;
            left -= len - at;
            at = 0;
            t = next;
            len = t.length();
        }
        put(v, t, at + left, way);
        return Math.abs(dist);
    }

    private static void put(Vehicle v, Track t, double at, int way) {
        double k = at / t.length();
        v.x = t.ax + (t.bx - t.ax) * k;
        v.y = t.ay + (t.by - t.ay) * k;
        v.z = t.az + (t.bz - t.az) * k;
        v.yaw = (float) Math.toDegrees(Math.atan2(-(t.bx - t.ax) * way, (t.bz - t.az) * way));
    }

    /** El raíl que sigue por donde acaba {@code t}, ya orientado; null si la vía se corta o no cabe. */
    private static Track next(World w, Vehicle v, Track t) {
        // Medio paso más allá del borde: el bloque de al lado
        int x = (int) Math.floor(t.bx + side(t.bx, t.bz, true)), z = (int) Math.floor(t.bz + side(t.bx, t.bz, false)), y = (int) Math.floor(t.by + .01);
        int fromX = (int) Math.floor((t.ax + t.bx) / 2), fromZ = (int) Math.floor((t.az + t.bz) / 2);
        if (x == fromX && z == fromZ) { // el borde cae en el propio bloque: es el del otro lado
            if (t.bx == Math.rint(t.bx)) x--;
            else z--;
        }
        for (int down = 0; down <= 1; down++) {
            Track n = at(w, x, y - down, z);
            if (n == null) continue;
            if (!joins(n.ax, n.ay, n.az, t)) n = n.turned();
            if (!joins(n.ax, n.ay, n.az, t)) continue;
            return room(w, v, x, y - down, z) ? n : null;
        }
        return null;
    }

    private static double side(double bx, double bz, boolean alongX) {
        boolean edgeX = bx == Math.rint(bx);
        return edgeX == alongX ? .25 : 0;
    }

    private static boolean joins(double x, double y, double z, Track t) {
        return Math.abs(x - t.bx) + Math.abs(y - t.by) + Math.abs(z - t.bz) < .01;
    }

    /** Si por encima de ese raíl cabe el vehículo: su columna libre. */
    private static boolean room(World w, Vehicle v, int x, int y, int z) {
        for (int up = 1; up < Math.ceil(v.def.height()); up++) {
            Block b = w.getBlockAt(x, y + up, z);
            if (!b.isPassable()) return false;
        }
        return true;
    }
}
