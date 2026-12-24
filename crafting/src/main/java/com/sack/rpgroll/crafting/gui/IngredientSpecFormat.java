package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.ingredient.IngredientSpec;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;

/**
 * Mini-DSL de una línea para escribir un {@link IngredientSpec} por chat:
 * {@code TIPO VALOR CANTIDAD [CALIDAD-MINIMA]}, ej.
 * {@code MATERIAL IRON_INGOT 2} o {@code ITEM_ID enchanted_gem 1 FINE}.
 * {@code ANY} no necesita valor: {@code ANY 1}.
 */
public final class IngredientSpecFormat {

    private IngredientSpecFormat() {
    }

    /** Con los materiales y los tags del servidor. */
    static IngredientSpec parse(String line) {
        return ChatFormats.ingredient(line, Material::isItem, IngredientSpecFormat::isTag);
    }

    private static boolean isTag(String name) {
        NamespacedKey key = NamespacedKey.fromString(name);
        return key != null && Bukkit.getTag(Tag.REGISTRY_ITEMS, key, Material.class) != null;
    }

    public static String format(IngredientSpec spec) {

        StringBuilder builder = new StringBuilder(spec.type().name());

        if (spec.value() != null) {
            builder.append(' ').append(spec.value());
        }

        builder.append(" x").append(spec.amount());

        if (spec.hasMinQuality()) {
            builder.append(" (min: ").append(spec.minQuality()).append(')');
        }

        return builder.toString();
    }

}
