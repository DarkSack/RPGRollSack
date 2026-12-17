package com.sack.rpgroll.mobs.listener;

import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Posiciones de los jugadores de un mundo tomadas una vez por pasada de IA
 * (M06): las criaturas consultan esta lista en vez de pedir al mundo todos
 * sus jugadores cada una, dos veces.
 */
public final class PlayerSnapshot {

    private final List<UUID> ids;
    private final List<double[]> positions;
    private final String world;

    private PlayerSnapshot(List<UUID> ids, List<double[]> positions, String world) {
        this.ids = List.copyOf(ids);
        this.positions = List.copyOf(positions);
        this.world = world;
    }

    public static PlayerSnapshot of(List<UUID> ids, List<double[]> xyz, String world) {
        if (ids.size() != xyz.size()) {
            throw new IllegalArgumentException("ids y posiciones de distinto tamaño");
        }
        return new PlayerSnapshot(ids, xyz, world);
    }

    /** Jugadores del mundo; con {@code targetsOnly} solo los de SURVIVAL/ADVENTURE (objetivos válidos). */
    public static PlayerSnapshot capture(World world, boolean targetsOnly) {

        List<UUID> ids = new ArrayList<>();
        List<double[]> xyz = new ArrayList<>();

        for (Player player : world.getPlayers()) {
            if (targetsOnly && player.getGameMode() != GameMode.SURVIVAL
                    && player.getGameMode() != GameMode.ADVENTURE) {
                continue;
            }
            var loc = player.getLocation();
            ids.add(player.getUniqueId());
            xyz.add(new double[]{loc.getX(), loc.getY(), loc.getZ()});
        }

        return new PlayerSnapshot(ids, xyz, world.getName());
    }

    public String world() {
        return world;
    }

    public Optional<UUID> nearest(double x, double y, double z, double range) {

        double best = range * range;
        UUID found = null;

        for (int i = 0; i < ids.size(); i++) {
            double d = distanceSquared(positions.get(i), x, y, z);
            if (d <= best) {
                best = d;
                found = ids.get(i);
            }
        }

        return Optional.ofNullable(found);
    }

    public List<UUID> within(double x, double y, double z, double range) {

        List<UUID> result = new ArrayList<>();
        double max = range * range;

        for (int i = 0; i < ids.size(); i++) {
            if (distanceSquared(positions.get(i), x, y, z) <= max) {
                result.add(ids.get(i));
            }
        }

        return result;
    }

    private static double distanceSquared(double[] p, double x, double y, double z) {
        double dx = p[0] - x;
        double dy = p[1] - y;
        double dz = p[2] - z;
        return dx * dx + dy * dy + dz * dz;
    }

}
