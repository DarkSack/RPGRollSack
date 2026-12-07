package com.sack.rpgroll.dungeons.structure;

import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StructureParser implements ContentParser<StructureDefinition> {

    static final String AIR = "minecraft:air";

    @Override
    public StructureDefinition parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("archivo sin campo obligatorio 'id'");
        }

        String displayName = config.getString("display-name", id);
        String description = config.getString("description", "");
        Material icon = parseMaterial(config.getString("icon"), Material.STONE_BRICKS);
        StructureSourceType sourceType = parseSourceType(config.getString("source", "CUSTOM"));

        if (sourceType == StructureSourceType.NATIVE || sourceType == StructureSourceType.SCHEMATIC) {
            return new StructureDefinition(id, displayName, description, icon, sourceType,
                    0, 0, 0, 0, 0, 0, Map.of(), List.of());
        }

        Map<Character, String> palette = parsePalette(config.getConfigurationSection("palette"));
        List<List<String>> layers = parseLayers(config.getList("layers"));

        int height = layers.size();
        int depth = layers.isEmpty() ? 0 : layers.get(0).size();
        int width = (layers.isEmpty() || layers.get(0).isEmpty()) ? 0 : layers.get(0).get(0).length();

        ConfigurationSection anchor = config.getConfigurationSection("anchor");
        int anchorX = anchor != null ? anchor.getInt("x", 0) : 0;
        int anchorY = anchor != null ? anchor.getInt("y", 0) : 0;
        int anchorZ = anchor != null ? anchor.getInt("z", 0) : 0;

        return new StructureDefinition(id, displayName, description, icon, sourceType,
                width, height, depth, anchorX, anchorY, anchorZ, palette, layers);
    }

    private StructureSourceType parseSourceType(String raw) {
        try {
            return StructureSourceType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return StructureSourceType.CUSTOM;
        }
    }

    private Material parseMaterial(String raw, Material fallback) {

        if (raw == null || raw.isBlank()) {
            return fallback;
        }

        Material material = Material.matchMaterial(raw);
        return material != null ? material : fallback;
    }

    /** '.' y ' ' son aire por convención, aunque no aparezcan en la paleta del YAML. */
    private Map<Character, String> parsePalette(ConfigurationSection section) {

        Map<Character, String> palette = new LinkedHashMap<>();
        palette.put('.', AIR);
        palette.put(' ', AIR);

        if (section == null) {
            return palette;
        }

        for (String key : section.getKeys(false)) {

            if (key.isEmpty()) {
                continue;
            }

            String state = normalizeState(section.getString(key));

            if (state == null) {
                continue;
            }

            palette.put(key.charAt(0), state);
        }

        return palette;
    }

    /**
     * Un material ({@code STONE_BRICKS}) o un estado de bloque ({@code [minecraft:]oak_stairs[facing=north]}) a la
     * forma {@code minecraft:<id>[...]}. Null si no es un material de Minecraft. Las propiedades no se revisan aquí:
     * las revisa {@code Bukkit.createBlockData} al validar y al pegar.
     */
    static String normalizeState(String raw) {

        if (raw == null || raw.isBlank()) {
            return null;
        }

        String value = raw.trim();
        int bracket = value.indexOf('[');
        String base = bracket < 0 ? value : value.substring(0, bracket);
        String properties = bracket < 0 ? "" : value.substring(bracket);

        if (bracket >= 0 && !properties.endsWith("]")) {
            return null;
        }

        int colon = base.indexOf(':');
        if (colon >= 0) {
            if (!base.substring(0, colon).equalsIgnoreCase(NamespacedKey.MINECRAFT)) {
                return null;
            }
            base = base.substring(colon + 1);
        }

        Material material = Material.matchMaterial(base);

        // Que sea un bloque y no un ítem lo comprueba Bukkit.createBlockData al validar y al pegar: Material.isBlock()
        // necesita el servidor en marcha.
        if (material == null) {
            return null;
        }

        return NamespacedKey.MINECRAFT + ":" + material.name().toLowerCase(Locale.ROOT) + properties;
    }

    private List<List<String>> parseLayers(List<?> raw) {

        List<List<String>> layers = new ArrayList<>();

        if (raw == null) {
            return layers;
        }

        for (Object layerObj : raw) {

            if (!(layerObj instanceof List<?> rowsRaw)) {
                continue;
            }

            List<String> rows = new ArrayList<>();

            for (Object rowObj : rowsRaw) {
                if (rowObj instanceof String row) {
                    rows.add(row);
                }
            }

            layers.add(rows);
        }

        return layers;
    }

}
