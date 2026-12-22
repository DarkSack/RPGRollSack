package com.sack.rpgroll.traders.integration;

import com.sack.rpgroll.structures.api.BuiltStructure;
import com.sack.rpgroll.structures.api.StructureModule;
import com.sack.rpgroll.structures.api.StructuresApi;
import com.sack.rpgroll.structures.catalog.Problem;
import com.sack.rpgroll.structures.storage.Box;
import com.sack.rpgroll.structures.storage.BuildRecord;
import com.sack.rpgroll.traders.spawn.Builds;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * El módulo {@code traders} de RPGRoll-Structures: las construcciones de una estructura con {@code module: {type: traders}}
 * atraen a los comerciantes que la piden. Structures avisa de cada una cada 10 s mientras su chunk esté cargado; la que
 * deja de avisar no cuenta. Solo se carga si el plugin está activo.
 */
public final class StructuresLink implements StructureModule, Builds {

    private static final int TICKS = 200;
    /** Tres avisos perdidos. */
    private static final long FORGET_MILLIS = 30_000;
    /** Hasta dónde llega «a su puerta»: dentro de una caseta casi nunca hay sitio, y un comerciante no entra sin llamar. */
    private static final int DOOR = 8;
    private static final int SLOPE = 4;

    private record Seen(BuildRecord build, String key, long at) {
    }

    private final Clock clock;
    private final Map<UUID, Seen> seen = new HashMap<>();

    StructuresLink(Clock clock) {
        this.clock = clock;
    }

    /** @throws IllegalStateException si ya hay un módulo con ese nombre (Traders recargado sin reiniciar el servidor) */
    public static StructuresLink register(Clock clock) {
        StructuresLink link = new StructuresLink(clock);
        StructuresApi api = Bukkit.getServicesManager().load(StructuresApi.class);
        if (api == null) {
            throw new IllegalStateException("RPGRoll-Structures no ofrece su API");
        }
        api.registerModule(link);
        return link;
    }

    @Override
    public String type() {
        return "traders";
    }

    @Override
    public List<Problem> validate(ConfigurationSection config) {
        return config.getKeys(false).stream().filter(k -> !k.equals("type"))
                .map(k -> new Problem("", k, "no existe: el módulo traders solo lleva type")).toList();
    }

    @Override
    public void onBuilt(BuiltStructure b) {
        onTick(b);
    }

    @Override
    public int tickEvery() {
        return TICKS;
    }

    @Override
    public void onTick(BuiltStructure b) {
        seen.put(b.record().id(), new Seen(b.record(), "structures:" + b.record().structure().toLowerCase(Locale.ROOT),
                clock.millis()));
    }

    @Override
    public void onRemoved(BuiltStructure b) {
        seen.remove(b.record().id());
    }

    private Stream<Seen> in(String world) {
        long oldest = clock.millis() - FORGET_MILLIS;
        seen.values().removeIf(s -> s.at() < oldest);
        return seen.values().stream().filter(s -> s.build().world().equals(world));
    }

    @Override
    public Set<String> near(String world, int x, int z, int radius) {
        return in(world).filter(s -> distance(s.build().box(), x, z) <= radius).map(Seen::key).collect(Collectors.toSet());
    }

    @Override
    public boolean at(String world, int x, int y, int z, Set<String> ids) {
        return in(world).filter(s -> ids.contains(s.key())).map(s -> s.build().box())
                .anyMatch(b -> distance(b, x, z) <= DOOR && y >= b.minY() - SLOPE && y <= b.maxY() + SLOPE);
    }

    private static double distance(Box b, int x, int z) {
        return Math.hypot(Math.max(0, Math.max(b.minX() - x, x - b.maxX())), Math.max(0, Math.max(b.minZ() - z, z - b.maxZ())));
    }
}
