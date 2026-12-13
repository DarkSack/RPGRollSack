package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/** ItemFactory e ItemCodec que crean y leen Stacks.plain (solo vanilla). */
public final class FakeItems {

    private FakeItems() {
    }

    public static ItemFactory factory() {
        return new ItemFactory((ref, amount) -> {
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
        return new ItemCodec(s -> (s.getType().name() + "x" + s.getAmount()).getBytes(StandardCharsets.UTF_8),
                b -> {
                    String[] parts = new String(b, StandardCharsets.UTF_8).split("x");
                    return Stacks.plain(Material.valueOf(parts[0]), Integer.parseInt(parts[1]));
                });
    }

    /** "EMERALDx2" de cada pila. */
    public static String describe(java.util.List<ItemStack> stacks) {
        return String.join(",", stacks.stream().map(s -> s.getType().name() + "x" + s.getAmount()).toList());
    }
}
