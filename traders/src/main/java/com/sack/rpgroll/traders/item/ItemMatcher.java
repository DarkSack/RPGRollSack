package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.menu.PaymentItems;
import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Reconoce lo que entrega el jugador. Vanilla: el material y nada más (sin nombre, encantamientos ni datos de
 * plugin), así una gema de RPGRoll-Items hecha sobre esmeralda no paga como esmeralda. RPGRoll-Items: su marca.
 * ItemsAdder, Oraxen y Nexo: el id que dice su plugin.
 * Otros tipos: igual que una muestra recién creada.
 */
public final class ItemMatcher {

    static final NamespacedKey ITEMS_ID = new NamespacedKey("rpgroll-items", "item-id");
    /** La marca con la que cada módulo guarda el id de sus ítems, por su tipo. */
    private static final Map<String, NamespacedKey> MARKS = Map.of("item", ITEMS_ID,
            "utilities", new NamespacedKey("rpgroll_utilities", "id"),
            "rpgcooking", new NamespacedKey("rpgroll_cooking", "id"));

    private final ItemFactory factory;

    public ItemMatcher(ItemFactory factory) {
        this.factory = factory;
    }

    public boolean matches(ItemStack stack, ItemRef ref) {
        return predicate(ref).test(stack);
    }

    /** Para comparar muchas pilas con la misma referencia creando la muestra una sola vez. */
    public Predicate<ItemStack> predicate(ItemRef ref) {
        Predicate<ItemStack> p = switch (ref.type()) {
            case "minecraft" -> {
                Material m = Material.matchMaterial(ref.id().toUpperCase(Locale.ROOT));
                yield m == null ? s -> false : s -> s.getType() == m && PaymentItems.isPlain(s);
            }
            case "item" -> s -> {
                if (!s.hasItemMeta()) {
                    return false;
                }
                ItemMeta meta = s.getItemMeta();
                return ref.id().equals(meta.getPersistentDataContainer().get(ITEMS_ID, PersistentDataType.STRING));
            };
            case OwnItems.TYPE -> s -> OwnItems.id(s).filter(ref.id()::equals).isPresent();
            default -> {
                Optional<ExternalItems> external = ExternalItems.of(ref.type());
                if (external.isPresent()) {
                    yield s -> external.get().idOf(s).filter(ref.id()::equals).isPresent();
                }
                Optional<ItemStack> sample = factory.create(ref, 1);
                yield sample.isEmpty() ? s -> false : s -> s.isSimilar(sample.get());
            }
        };
        return s -> !isEmpty(s) && p.test(s);
    }

    /** Qué es esa pila, con las mismas reglas; vacío si lleva datos que aquí no se saben leer. */
    public static Optional<ItemRef> ref(ItemStack stack) {
        if (isEmpty(stack)) {
            return Optional.empty();
        }
        Optional<ItemRef> variant = VanillaVariants.ref(stack);
        if (variant.isPresent()) {
            return variant;
        }
        if (PaymentItems.isPlain(stack)) {
            return Optional.of(vanilla(stack.getType()));
        }
        Optional<String> own = OwnItems.id(stack);
        if (own.isPresent()) {
            return Optional.of(new ItemRef(OwnItems.TYPE, own.get()));
        }
        PersistentDataContainer data = stack.getItemMeta().getPersistentDataContainer();
        for (Map.Entry<String, NamespacedKey> mark : MARKS.entrySet()) {
            String id = data.get(mark.getValue(), PersistentDataType.STRING);
            if (id != null) {
                return Optional.of(new ItemRef(mark.getKey(), id));
            }
        }
        return ExternalItems.ref(stack);
    }

    public static ItemRef vanilla(Material material) {
        return new ItemRef("minecraft", material.name().toLowerCase(Locale.ROOT));
    }

    /** Hueco vacío. Sin {@code Material.isAir()}, que consulta el registro del servidor. */
    static boolean isEmpty(ItemStack s) {
        if (s == null || s.getAmount() <= 0) {
            return true;
        }
        Material m = s.getType();
        return m == Material.AIR || m == Material.CAVE_AIR || m == Material.VOID_AIR;
    }
}
