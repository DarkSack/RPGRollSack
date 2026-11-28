package com.sack.rpgroll.utilities.device;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Marcadores en el PDC del chunk: {@code rpgroll_utilities:devices} = JSON {@code {"x,y,z": "uuid|type|owner"}}.
 * Viajan con el chunk, así que el portador y su marcador se guardan juntos.
 */
public final class ChunkMarkers {
    public record Marker(UUID id, String type, UUID owner) {
    }

    private static final NamespacedKey KEY = new NamespacedKey("rpgroll_utilities", "devices");
    private static final Gson GSON = new Gson();
    private static final Type MAP = new TypeToken<Map<String, String>>() { }.getType();

    public void put(Chunk chunk, BlockPos pos, UUID id, String type, UUID owner) {
        Map<String, String> m = raw(chunk);
        m.put(key(pos), id + "|" + type + "|" + owner);
        write(chunk, m);
    }

    public void remove(Chunk chunk, BlockPos pos) {
        Map<String, String> m = raw(chunk);
        if (m.remove(key(pos)) != null) {
            write(chunk, m);
        }
    }

    public Map<BlockPos, Marker> read(Chunk chunk) {
        String world = chunk.getWorld().getName();
        Map<BlockPos, Marker> out = new HashMap<>();
        raw(chunk).forEach((k, v) -> {
            String[] c = k.split(",");
            String[] p = v.split("\\|");
            out.put(new BlockPos(world, Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2])),
                    new Marker(UUID.fromString(p[0]), p[1], UUID.fromString(p[2])));
        });
        return out;
    }

    private static String key(BlockPos p) {
        return p.x() + "," + p.y() + "," + p.z();
    }

    private static Map<String, String> raw(Chunk chunk) {
        String json = chunk.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        Map<String, String> m = json == null ? null : GSON.fromJson(json, MAP);
        return m == null ? new HashMap<>() : m;
    }

    private static void write(Chunk chunk, Map<String, String> m) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        if (m.isEmpty()) {
            pdc.remove(KEY);
        } else {
            pdc.set(KEY, PersistentDataType.STRING, GSON.toJson(m));
        }
    }
}
