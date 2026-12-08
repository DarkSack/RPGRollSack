package com.sack.rpgroll.dungeons.structure.nbt;

import com.sack.rpgroll.dungeons.structure.StructureDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Convierte una estructura CUSTOM (paleta y capas) en una plantilla {@code .nbt} de Minecraft, la que usa el
 * datapack de las ruinas naturales. x es la columna, y la capa y z la fila; el anclaje no cuenta. Un {@code '.'}
 * escribe aire (vacía el terreno); un espacio, o un carácter que no está en la paleta, no escribe nada (el
 * terreno queda como esté).
 */
public final class TemplateWriter {

    private static final char KEEP_TERRAIN = ' ';

    /**
     * La versión del formato que escribe este archivo (Name/Properties, el de 26.1.2). Un servidor más nuevo ve una
     * plantilla vieja y la convierte; con su propia versión no la convertiría y leería cada bloque como aire.
     */
    static final int FORMAT_DATA_VERSION = 4790;

    private TemplateWriter() {
    }

    public static byte[] fromCustom(StructureDefinition def) {

        Map<String, Integer> stateIndex = new LinkedHashMap<>();
        List<Map<String, Object>> palette = new ArrayList<>();
        List<Map<String, Object>> blocks = new ArrayList<>();
        List<List<String>> layers = def.layers();

        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z);
                for (int x = 0; x < row.length(); x++) {
                    char symbol = row.charAt(x);
                    String state = def.palette().get(symbol);
                    if (symbol == KEEP_TERRAIN || state == null) {
                        continue;
                    }
                    Integer index = stateIndex.get(state);
                    if (index == null) {
                        index = palette.size();
                        stateIndex.put(state, index);
                        palette.add(paletteEntry(state));
                    }
                    Map<String, Object> block = new LinkedHashMap<>();
                    block.put("pos", List.of(x, y, z));
                    block.put("state", index);
                    blocks.add(block);
                }
            }
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("DataVersion", FORMAT_DATA_VERSION);
        root.put("size", List.of(def.width(), def.height(), def.depth()));
        root.put("palette", palette);
        root.put("blocks", blocks);
        root.put("entities", List.of());
        return NbtWriter.gzip(root);
    }

    /** {@code minecraft:x[a=b,c=d]} → {@code {Name: minecraft:x, Properties: {a: b, c: d}}}. */
    private static Map<String, Object> paletteEntry(String state) {

        Map<String, Object> entry = new LinkedHashMap<>();
        int bracket = state.indexOf('[');

        if (bracket < 0) {
            entry.put("Name", state);
            return entry;
        }

        entry.put("Name", state.substring(0, bracket));
        Map<String, Object> properties = new LinkedHashMap<>();
        String inside = state.substring(bracket + 1, state.length() - 1);

        for (String pair : inside.split(",")) {
            int equals = pair.indexOf('=');
            if (equals > 0) {
                properties.put(pair.substring(0, equals).trim(), pair.substring(equals + 1).trim());
            }
        }

        if (!properties.isEmpty()) {
            entry.put("Properties", properties);
        }

        return entry;
    }
}
