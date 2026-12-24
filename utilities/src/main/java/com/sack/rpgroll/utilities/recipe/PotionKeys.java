package com.sack.rpgroll.utilities.recipe;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Las claves de receta de las pociones del juego: {@code <MATERIAL>/<tipo>}, por ejemplo {@code POTION/long_swiftness}. */
public final class PotionKeys {
    private static final Set<Material> BOTTLES = Set.of(Material.POTION, Material.SPLASH_POTION, Material.LINGERING_POTION);
    private static final String LONG = "long_";
    private static final String STRONG = "strong_";

    private PotionKeys() {
    }

    public static boolean is(String key) {
        return key.indexOf('/') > 0;
    }

    /** Vacío si no es una poción, si lleva algo más que su tipo (nombre, color, efectos) o si es una botella de agua. */
    public static Optional<String> of(ItemStack s) {
        if (!BOTTLES.contains(s.getType()) || !(s.getItemMeta() instanceof PotionMeta m)) return Optional.empty();
        PotionType type = m.getBasePotionType();
        if (type == null || type == PotionType.WATER) return Optional.empty();
        String key = s.getType().name() + "/" + type.name().toLowerCase(Locale.ROOT);
        return create(key).filter(s::isSimilar).map(p -> key);
    }

    /** Vacío si la clave no es de una poción que exista en esta versión. */
    public static Optional<ItemStack> create(String key) {
        int cut = key.indexOf('/');
        Material bottle = cut < 0 ? null : Material.getMaterial(key.substring(0, cut));
        if (bottle == null || !BOTTLES.contains(bottle)) return Optional.empty();
        PotionType type;
        try {
            type = PotionType.valueOf(key.substring(cut + 1).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        ItemStack out = new ItemStack(bottle);
        out.editMeta(PotionMeta.class, m -> m.setBasePotionType(type));
        return Optional.of(out);
    }

    /** Su nombre, en el idioma de cada cliente. El juego llama igual a la larga y a la fuerte: aquí llevan + y II. */
    public static Component name(String key) {
        int cut = key.indexOf('/');
        String type = key.substring(cut + 1);
        boolean longer = type.startsWith(LONG);
        boolean stronger = type.startsWith(STRONG);
        String effect = longer ? type.substring(LONG.length()) : stronger ? type.substring(STRONG.length()) : type;
        Component name = Component.translatable("item.minecraft." + key.substring(0, cut).toLowerCase(Locale.ROOT) + ".effect." + effect);
        return longer ? name.append(Component.text(" +")) : stronger ? name.append(Component.text(" II")) : name;
    }
}
