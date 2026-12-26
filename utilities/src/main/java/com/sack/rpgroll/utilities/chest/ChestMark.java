package com.sack.rpgroll.utilities.chest;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.Map;
import java.util.UUID;

/**
 * Lo que un cofre del juego lleva apuntado en sus propios datos; Paper lo guarda junto con su contenido.
 *
 * @param pos  dónde estaba: una copia del bloque lleva la misma marca en otro sitio
 * @param base la última tanda que la base confirmó
 * @param open lo que entró (+) o salió (−) de cada objeto desde esa tanda
 */
public record ChestMark(UUID id, BlockPos pos, long base, Map<String, Integer> open) {
    private static final Gson GSON = new Gson();

    /** Con tipos simples: así se lee igual con cualquier versión de Gson. */
    private static final class Json {
        String id;
        String world;
        int x;
        int y;
        int z;
        long base;
        Map<String, Integer> open;
    }

    public ChestMark {
        open = Map.copyOf(open);
    }

    public String encode() {
        Json j = new Json();
        j.id = id.toString();
        j.world = pos.world();
        j.x = pos.x();
        j.y = pos.y();
        j.z = pos.z();
        j.base = base;
        j.open = open;
        return GSON.toJson(j);
    }

    /** Null si no se entiende: datos de otra versión o tocados a mano. */
    public static ChestMark decode(String s) {
        try {
            Json j = s == null ? null : GSON.fromJson(s, Json.class);
            return j == null || j.id == null || j.world == null || j.open == null ? null
                    : new ChestMark(UUID.fromString(j.id), new BlockPos(j.world, j.x, j.y, j.z), j.base, j.open);
        } catch (JsonParseException | IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }
}
