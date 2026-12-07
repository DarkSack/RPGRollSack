package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Locale;

/**
 * Una ruina natural: una estructura de la biblioteca que Minecraft coloca sola en chunks nuevos por el datapack
 * que escribe Dungeons ({@code naturals/<id>.yml}).
 *
 * @param biomes        biomas o etiquetas ({@code #minecraft:is_forest}); definen también la dimensión
 * @param spacing       tamaño de la rejilla, en chunks
 * @param separation    distancia mínima entre dos, en chunks; debe ser menor que {@code spacing}
 * @param avoid         null si no hay que alejarse de otro conjunto de estructuras
 * @param lootTable     null si los cofres quedan como vengan en la estructura
 * @param respawnMillis -1 si una vez despejada no vuelve a armarse
 */
public record NaturalDefinition(String id, boolean enabled, String displayName, String structureId,
        List<String> biomes, int spacing, int separation, int salt, Placement placement, Terrain terrain,
        Avoid avoid, List<GuardianSpec> guardians, String lootTable, long respawnMillis) implements RPGContent {

    public enum PlacementType { SURFACE, FIXED_HEIGHT }

    /** {@code sink} solo cuenta en superficie; {@code minY}/{@code maxY} solo a altura fija. */
    public record Placement(PlacementType type, int sink, int minY, int maxY) {
    }

    /** Cómo se asienta en el terreno: el {@code terrain_adaptation} del datapack. */
    public enum Terrain {
        NONE, BEARD_THIN, BEARD_BOX, BURY, ENCAPSULATE;

        public String json() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Avoid(String structureSet, int chunks) {
    }
}
