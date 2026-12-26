package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Un pulso de escáner: las tres menas distintas más cercanas, con su dirección aproximada y nunca su sitio exacto. Mira una capa por tick y
 * solo en chunks cargados.
 */
public final class Scanner {
    /** Ticks entre dos pulsos. */
    private static final int REST = 300;

    private static final class Pulse {
        private Player who;
        private World world;
        private int x, y, z, radius, detail, layer;
        private float yaw;
        /** De cada mena, la más cercana: dx, dy, dz. */
        private final Map<Material, int[]> found = new EnumMap<>(Material.class);
    }

    private final Map<UUID, Pulse> running = new HashMap<>();
    private final LangManager lang;

    Scanner(LangManager lang) {
        this.lang = lang;
    }

    /** Empieza uno si el vehículo lleva escáner, energía y descansó. Devuelve la clave del motivo si no. */
    public String start(Vehicle v, Player p, int now) {
        int radius = (int) v.stats().sum("scan");
        long cost = (long) v.stats().sum("scan-energy");
        if (radius <= 0) return "scan.none";
        if (now < v.scanAt || running.containsKey(v.id)) return "scan.wait";
        if (v.energy < cost) return "scan.energy";
        v.energy -= cost;
        v.scanAt = now + REST;
        Pulse s = new Pulse();
        s.who = p;
        s.world = p.getWorld();
        s.x = (int) Math.floor(v.x);
        s.y = (int) Math.floor(v.y);
        s.z = (int) Math.floor(v.z);
        s.yaw = v.yaw;
        s.radius = Math.min(32, radius);
        s.detail = (int) v.stats().sum("scan-detail");
        s.layer = -s.radius;
        running.put(v.id, s);
        p.getWorld().playSound(p, Sound.BLOCK_BEACON_POWER_SELECT, .6f, 1.6f);
        p.getWorld().spawnParticle(Particle.SONIC_BOOM, v.x, v.y + v.def.height() + .5, v.z, 1);
        return null;
    }

    void tick() {
        if (running.isEmpty()) return;
        running.values().removeIf(s -> {
            if (!s.who.isOnline() || s.who.getWorld() != s.world) return true;
            layer(s);
            if (++s.layer <= s.radius) return false;
            report(s);
            return true;
        });
    }

    private static void layer(Pulse s) {
        int y = s.y + s.layer, r = s.radius;
        if (y < s.world.getMinHeight() || y >= s.world.getMaxHeight()) return;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (!s.world.isChunkLoaded(s.x + dx >> 4, s.z + dz >> 4)) continue;
                Material m = s.world.getType(s.x + dx, y, s.z + dz);
                if (!m.name().endsWith("_ORE") && m != Material.ANCIENT_DEBRIS) continue;
                int[] at = {dx, s.layer, dz};
                s.found.merge(m, at, (a, b) -> far(b) < far(a) ? b : a);
            }
        }
    }

    private static int far(int[] d) {
        return d[0] * d[0] + d[1] * d[1] + d[2] * d[2];
    }

    private void report(Pulse s) {
        if (s.found.isEmpty()) {
            lang.send(s.who, "scan.nothing", "radius", s.radius);
            return;
        }
        lang.send(s.who, "scan.title");
        s.found.entrySet().stream().sorted(Comparator.comparingInt(e -> far(e.getValue()))).limit(3).forEach(e -> {
            int[] d = e.getValue();
            Component what = s.detail > 1 ? Component.translatable(e.getKey()) : lang.component("scan.ore");
            String height = s.detail < 2 || Math.abs(d[1]) < 3 ? "" : lang.raw(d[1] > 0 ? "scan.above" : "scan.below");
            String away = s.detail < 3 ? "" : lang.raw("scan.away", "blocks", Math.max(5, Math.round(Math.sqrt(far(d)) / 5) * 5));
            lang.send(s.who, "scan.hit", "what", what, "where", lang.raw("scan.way_" + way(s.yaw, d)), "height", height, "away", away);
        });
    }

    /** Una de ocho direcciones respecto al vehículo: 0 = delante y siguiendo hacia la derecha. */
    static int way(float yaw, int[] d) {
        double to = Math.toDegrees(Math.atan2(-d[0], d[2]));
        return (int) Math.round((ArmMath.off(yaw, to) + 360) % 360 / 45) % 8;
    }
}
