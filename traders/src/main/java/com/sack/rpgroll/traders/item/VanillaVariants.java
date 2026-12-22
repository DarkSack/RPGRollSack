package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.menu.PaymentItems;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.traders.model.ItemRef;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Lo de Minecraft que el material no distingue: {@code potion:strong_healing}, {@code splash_potion:swiftness},
 * {@code lingering_potion:poison} y {@code book:sharpness/5}.
 */
public final class VanillaVariants {

    private static final Map<String, Material> POTIONS = new TreeMap<>(Map.of("potion", Material.POTION,
            "splash_potion", Material.SPLASH_POTION, "lingering_potion", Material.LINGERING_POTION));
    private static final String BOOK = "book";
    /** Hasta donde llega Minecraft. */
    private static final int MAX_LEVEL = 255;

    private VanillaVariants() {
    }

    public static List<Things.Give> all() {
        return all(ItemStack::of, () -> {
            Map<String, Enchantment> out = new TreeMap<>();
            RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).stream()
                    .filter(e -> e.getKey().getNamespace().equals(NamespacedKey.MINECRAFT))
                    .forEach(e -> out.put(e.getKey().getKey(), e));
            return out;
        });
    }

    static List<Things.Give> all(Function<Material, ItemStack> blank, Supplier<Map<String, Enchantment>> enchantments) {
        List<Things.Give> out = new ArrayList<>();
        POTIONS.forEach((type, material) -> out.add(give(type, () -> Arrays.stream(PotionType.values())
                .map(VanillaVariants::id).toList(), id -> potion(blank, material, id))));
        out.add(give(BOOK, () -> enchantments.get().entrySet().stream().flatMap(e -> IntStream
                        .rangeClosed(1, e.getValue().getMaxLevel()).mapToObj(level -> e.getKey() + "/" + level)).toList(),
                id -> book(blank, enchantments.get(), id)));
        return out;
    }

    private static Things.Give give(String type, Supplier<Collection<String>> ids,
                                    Function<String, Optional<ItemStack>> create) {
        return new Things.Give() {
            @Override
            public String type() {
                return type;
            }

            @Override
            public Collection<String> ids() {
                return ids.get();
            }

            @Override
            public Optional<ItemStack> create(String id) {
                return create.apply(id);
            }
        };
    }

    private static String id(PotionType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    private static Optional<ItemStack> potion(Function<Material, ItemStack> blank, Material material, String id) {
        return Arrays.stream(PotionType.values()).filter(t -> id(t).equals(id)).findFirst().map(type -> {
            ItemStack stack = blank.apply(material);
            PotionMeta meta = (PotionMeta) stack.getItemMeta();
            meta.setBasePotionType(type);
            stack.setItemMeta(meta);
            return stack;
        });
    }

    private static Optional<ItemStack> book(Function<Material, ItemStack> blank, Map<String, Enchantment> enchantments,
                                            String id) {
        int slash = id.indexOf('/');
        Enchantment enchantment = slash < 0 ? null : enchantments.get(id.substring(0, slash));
        int level;
        try {
            level = Integer.parseInt(id.substring(slash + 1));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (enchantment == null || level < 1 || level > MAX_LEVEL) {
            return Optional.empty();
        }
        ItemStack stack = blank.apply(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) stack.getItemMeta();
        meta.addStoredEnchant(enchantment, level, true);
        stack.setItemMeta(meta);
        return Optional.of(stack);
    }

    /** Qué poción o qué libro es; vacío si no es ninguno, o si lleva algo más y no se podría volver a crear igual. */
    static Optional<ItemRef> ref(ItemStack stack) {
        if (!stack.hasItemMeta() || !PaymentItems.isPlain(stack)) {
            return Optional.empty();
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta instanceof PotionMeta potion && potion.getBasePotionType() != null && !potion.hasCustomEffects()) {
            return POTIONS.entrySet().stream().filter(e -> e.getValue() == stack.getType()).findFirst()
                    .map(e -> new ItemRef(e.getKey(), id(potion.getBasePotionType())));
        }
        if (meta instanceof EnchantmentStorageMeta book && book.getStoredEnchants().size() == 1) {
            Map.Entry<Enchantment, Integer> only = book.getStoredEnchants().entrySet().iterator().next();
            NamespacedKey key = only.getKey().getKey();
            if (key.getNamespace().equals(NamespacedKey.MINECRAFT)) {
                return Optional.of(new ItemRef(BOOK, key.getKey() + "/" + only.getValue()));
            }
        }
        return Optional.empty();
    }
}
