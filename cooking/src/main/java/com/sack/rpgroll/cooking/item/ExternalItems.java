package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.Locale;
import java.util.Optional;

/** Los ítems que no son de Cooking: los de Minecraft y los que otros módulos ofrecen a {@code /dar}. */
public final class ExternalItems {

    private ExternalItems() {
    }

    public static boolean exists(ItemRef ref) {
        return ref.type().equals(ItemRef.VANILLA) ? material(ref) != null : source(ref).isPresent();
    }

    public static Optional<ItemStack> create(ItemRef ref) {
        if (!ref.type().equals(ItemRef.VANILLA)) {
            return source(ref).flatMap(s -> s.create(ref.id()));
        }
        Material type = material(ref);
        if (type == null) {
            return Optional.empty();
        }
        ItemStack item = ItemStack.of(type);
        if (type == Material.POTION) { // sin tipo sería una poción imposible: aquí siempre es agua
            PotionMeta meta = (PotionMeta) item.getItemMeta();
            meta.setBasePotionType(PotionType.WATER);
            item.setItemMeta(meta);
        }
        return Optional.of(item);
    }

    private static Material material(ItemRef ref) {
        Material type = Material.getMaterial(ref.id().toUpperCase(Locale.ROOT));
        return type != null && type.isItem() && !type.isAir() ? type : null;
    }

    private static Optional<Things.Give> source(ItemRef ref) {
        return Things.sources(Things.Give.class).stream().filter(s -> s.type().equals(ref.type()) && s.ids().contains(ref.id()))
                .findFirst();
    }
}
