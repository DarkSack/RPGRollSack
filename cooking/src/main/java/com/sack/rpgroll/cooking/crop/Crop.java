package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;

import java.util.Set;

/**
 * Un cultivo.
 *
 * @param bed        en qué se planta
 * @param light      con qué luz crece
 * @param damp       humedad que le va bien; vacío, cualquiera
 * @param stageTicks lo que dura cada etapa a velocidad 1
 * @param fruitTicks en un árbol, lo que tarda la fruta en madurar; 0 en los demás
 * @param min        lo menos que da una cosecha
 * @param regrow     etapa a la que vuelve al cosecharlo, o {@link #REPLANT} si se arranca
 * @param tree       con qué se hace el árbol; null en los demás
 */
public record Crop(String id, ItemRef item, ItemRef seed, Form form, Bed bed, Light light, Set<Climate.Heat> heat, Set<Climate.Damp> damp,
        int stageTicks, int fruitTicks, int min, int max, int regrow, SeedSource source, TreeShape tree) {

    /** De 0, el brote, a {@link #RIPE}. */
    public static final int STAGES = 5;
    public static final int RIPE = STAGES - 1;
    public static final int REPLANT = -1;

    public enum Form {
        PLANT,
        /** Ocupa dos bloques desde la etapa 2. */
        TALL,
        TREE
    }

    public enum Bed {
        FARMLAND, DIRT,
        /** Agua quieta de un bloque de hondo; la planta va en el aire, encima. */
        WATER,
        /** Un tronco. */
        LOG,
        /** Arena o tierra de almas. */
        SOUL;

        /** Solo la tierra labrada se seca. */
        public boolean dries() {
            return this == FARMLAND;
        }
    }

    public enum Light {
        SUN, DARK,
        /** De noche y bajo el cielo. */
        NIGHT, ANY
    }

    /**
     * De dónde sale la primera semilla.
     *
     * @param heat   en qué biomas; vacío, en todos. Igual con {@code damp}
     * @param biomes trozos del nombre del bioma, como {@code forest}; vacío, cualquiera
     * @param chests en qué cofres sale, por su botín: {@code nether_bridge}
     */
    public record SeedSource(Set<Material> blocks, Set<Climate.Heat> heat, Set<Climate.Damp> damp, Set<String> biomes, double chance,
            Set<String> chests, double chestChance) {

        public boolean grows(Material block, Climate climate, String biome) {
            return blocks.contains(block) && (heat.isEmpty() || heat.contains(climate.heat()))
                    && (damp.isEmpty() || damp.contains(climate.damp()))
                    && (biomes.isEmpty() || biomes.stream().anyMatch(biome::contains));
        }
    }

    public record TreeShape(Material log, Material leaves) {
    }

    public boolean likes(Climate climate) {
        return heat.contains(climate.heat()) && (damp.isEmpty() || damp.contains(climate.damp()));
    }
}
