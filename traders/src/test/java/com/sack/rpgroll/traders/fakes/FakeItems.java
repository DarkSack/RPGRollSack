package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.OwnItems;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** ItemFactory e ItemCodec que crean y leen lo de vanilla y los objetos propios. */
public final class FakeItems {

    private FakeItems() {
    }

    public static ItemFactory factory() {
        return new ItemFactory((ref, amount) -> {
            if (ref.type().equals("traders")) {
                return ref.id().equals("no_existe") ? Optional.empty() : Optional.of(Stacks.own(Material.PAPER, ref.id(), amount));
            }
            if (ref.type().endsWith("potion")) { // las de verdad se miran en VanillaVariantsTest
                return Arrays.stream(PotionType.values()).filter(p -> p.name().equalsIgnoreCase(ref.id())).findFirst()
                        .map(p -> Stacks.plain(Material.valueOf(ref.type().toUpperCase(Locale.ROOT)), amount));
            }
            if (ref.type().equals("book")) {
                return Optional.of(Stacks.plain(Material.ENCHANTED_BOOK, amount));
            }
            if (!ref.type().equals("minecraft")) {
                return Optional.empty();
            }
            try {
                return Optional.of(Stacks.plain(Material.valueOf(ref.id().toUpperCase(Locale.ROOT)), amount));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        });
    }

    public static ItemCodec codec() {
        return new ItemCodec(s -> (name(s) + "x" + s.getAmount()).getBytes(StandardCharsets.UTF_8),
                b -> {
                    String text = new String(b, StandardCharsets.UTF_8);
                    String name = text.substring(0, text.lastIndexOf('x'));
                    int amount = Integer.parseInt(text.substring(text.lastIndexOf('x') + 1));
                    return name.startsWith("traders:") ? Stacks.own(Material.PAPER, name.substring(8), amount)
                            : Stacks.plain(Material.valueOf(name), amount);
                });
    }

    private static String name(ItemStack s) {
        return OwnItems.id(s).map(id -> "traders:" + id).orElseGet(() -> s.getType().name());
    }

    /** "EMERALDx2" de cada pila. */
    public static String describe(java.util.List<ItemStack> stacks) {
        return String.join(",", stacks.stream().map(s -> name(s) + "x" + s.getAmount()).toList());
    }
}
