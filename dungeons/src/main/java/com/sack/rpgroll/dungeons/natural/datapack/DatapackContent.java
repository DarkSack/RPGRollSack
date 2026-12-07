package com.sack.rpgroll.dungeons.natural.datapack;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Los archivos del datapack de una ruina natural, con el mismo formato que se probó en 26.1.2 y 26.3 (diseño §9).
 * Solo estos cinco tipos de archivo: un datapack que el servidor no entiende le impide arrancar.
 */
public final class DatapackContent {

    public static final String NAMESPACE = "rpgroll_dungeons";

    /** Formatos 101.0 (26.1.2) a 121.0 (26.3), los dos probados. */
    public static final String PACK_MCMETA = "{\n  \"pack\": {\n"
            + "    \"description\": \"RPGRoll-Dungeons: ruinas naturales\",\n"
            + "    \"min_format\": [101, 0],\n    \"max_format\": [121, 0]\n  }\n}\n";

    /** Ids que sirven como ruta de recurso y como clave del manifiesto: otro id impediría arrancar al servidor. */
    public static final Pattern SAFE_ID = Pattern.compile("[a-z0-9_]{1,64}");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DATA = "data/" + NAMESPACE + "/";

    private DatapackContent() {
    }

    /** Ruta → contenido de los cinco archivos de {@code n}; inactiva lleva la etiqueta de biomas vacía. */
    public static SortedMap<String, byte[]> filesFor(NaturalDefinition n, boolean active, byte[] template) {
        String id = n.id();
        SortedMap<String, byte[]> files = new TreeMap<>();
        files.put(nbtPath(id), template);
        files.put(biomeTagPath(id), biomeTag(active ? n.biomes() : List.of()));
        files.put(poolPath(id), json(pool(id)));
        files.put(structurePath(id), json(structure(n)));
        files.put(structureSetPath(id), json(structureSet(n)));
        return files;
    }

    /** Las rutas de {@link #filesFor}, en el mismo orden. */
    public static List<String> pathsFor(String id) {
        return List.of(nbtPath(id), biomeTagPath(id), structurePath(id), structureSetPath(id), poolPath(id));
    }

    private static String nbtPath(String id) {
        return DATA + "structure/" + id + ".nbt";
    }

    private static String poolPath(String id) {
        return DATA + "worldgen/template_pool/" + id + "/start.json";
    }

    private static String structurePath(String id) {
        return DATA + "worldgen/structure/" + id + ".json";
    }

    private static String structureSetPath(String id) {
        return DATA + "worldgen/structure_set/" + id + ".json";
    }

    public static String biomeTagPath(String id) {
        return DATA + "tags/worldgen/biome/has_structure/" + id + ".json";
    }

    /** Cada bioma con {@code required:false}: uno que no exista en esta versión no rompe el datapack. */
    public static byte[] biomeTag(List<String> biomes) {
        JsonArray values = new JsonArray();
        for (String biome : biomes) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", biome);
            entry.addProperty("required", false);
            values.add(entry);
        }
        JsonObject tag = new JsonObject();
        tag.add("values", values);
        return json(tag);
    }

    private static JsonObject structure(NaturalDefinition n) {
        JsonObject s = new JsonObject();
        s.addProperty("type", "minecraft:jigsaw");
        s.addProperty("biomes", "#" + NAMESPACE + ":has_structure/" + n.id());
        boolean surface = n.placement().type() == PlacementType.SURFACE;
        s.addProperty("step", surface ? "surface_structures" : "underground_structures");
        s.add("spawn_overrides", new JsonObject());
        s.addProperty("terrain_adaptation", n.terrain().json());
        s.addProperty("start_pool", NAMESPACE + ":" + n.id() + "/start");
        s.addProperty("size", 1);
        if (surface) {
            s.add("start_height", absolute(-n.placement().sink()));
            s.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
        } else {
            JsonObject height = new JsonObject();
            height.addProperty("type", "minecraft:uniform");
            height.add("min_inclusive", absolute(n.placement().minY()));
            height.add("max_inclusive", absolute(n.placement().maxY()));
            s.add("start_height", height);
        }
        s.addProperty("max_distance_from_center", 80);
        s.addProperty("use_expansion_hack", false);
        return s;
    }

    private static JsonObject structureSet(NaturalDefinition n) {
        JsonObject entry = new JsonObject();
        entry.addProperty("structure", NAMESPACE + ":" + n.id());
        entry.addProperty("weight", 1);
        JsonArray structures = new JsonArray();
        structures.add(entry);

        JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("spacing", n.spacing());
        placement.addProperty("separation", n.separation());
        placement.addProperty("salt", n.salt());
        if (n.avoid() != null) {
            JsonObject zone = new JsonObject();
            zone.addProperty("other_set", n.avoid().structureSet());
            zone.addProperty("chunk_count", n.avoid().chunks());
            placement.add("exclusion_zone", zone);
        }

        JsonObject set = new JsonObject();
        set.add("structures", structures);
        set.add("placement", placement);
        return set;
    }

    private static JsonObject pool(String id) {
        JsonObject element = new JsonObject();
        element.addProperty("element_type", "minecraft:single_pool_element");
        element.addProperty("location", NAMESPACE + ":" + id);
        element.addProperty("projection", "rigid");
        JsonObject processors = new JsonObject();
        processors.add("processors", new JsonArray());
        element.add("processors", processors);

        JsonObject weighted = new JsonObject();
        weighted.addProperty("weight", 1);
        weighted.add("element", element);
        JsonArray elements = new JsonArray();
        elements.add(weighted);

        JsonObject pool = new JsonObject();
        pool.addProperty("fallback", "minecraft:empty");
        pool.add("elements", elements);
        return pool;
    }

    private static JsonObject absolute(int y) {
        JsonObject o = new JsonObject();
        o.addProperty("absolute", y);
        return o;
    }

    private static byte[] json(JsonObject o) {
        return (GSON.toJson(o) + "\n").getBytes(StandardCharsets.UTF_8);
    }
}
