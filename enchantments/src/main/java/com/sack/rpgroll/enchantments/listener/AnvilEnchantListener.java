package com.sack.rpgroll.enchantments.listener;

import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.item.EnchantmentItem;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;
import java.util.Optional;

/**
 * El yunque con encantamientos del plugin: un libro sobre un ítem lo aplica, dos libros iguales suben
 * un nivel y juntar dos ítems junta también los suyos. Se suman como los vanilla: dos niveles iguales
 * dan el siguiente y, si no, queda el mayor.
 * <p>
 * También conserva los niveles vanilla por encima del máximo (los del Súper encantador): el yunque los
 * recorta al máximo del juego en cuanto el libro o el ítem de la derecha los lleva.
 */
public class AnvilEnchantListener implements Listener {

    /** A partir de 40 niveles el yunque dice "¡Demasiado caro!" y no deja sacar el resultado. */
    private static final int MAX_COST = 39;

    private final EnchantmentManager manager;
    private final EnchantmentItem enchantmentItem;

    public AnvilEnchantListener(EnchantmentManager manager, EnchantmentItem enchantmentItem) {
        this.manager = manager;
        this.enchantmentItem = enchantmentItem;
    }

    /** Nivel al juntar dos: iguales suben uno hasta {@code max}; distintos, el mayor. */
    static int merged(int left, int right, int max) {
        return left == right && left < max ? left + 1 : Math.max(left, right);
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {

        ItemStack left = event.getInventory().getItem(0);
        ItemStack right = event.getInventory().getItem(1);

        if (left == null || left.getType().isAir() || right == null || right.getType().isAir()) {
            return;
        }

        Optional<EnchantmentItem.BookContents> book = enchantmentItem.readBook(right);

        if (book.isPresent()) {
            withBook(event, left, book.get());
            return;
        }

        ItemStack result = event.getResult();

        if (result == null || result.getType().isAir()) {
            return;
        }

        ItemStack changed = result.clone();
        keepVanillaLevels(left, right, changed);

        if (left.getType() == right.getType()) {
            enchantmentItem.getAll(right).forEach((id, level) -> manager.get(id).ifPresent(enchantment ->
                    enchantmentItem.apply(changed, enchantment, Math.min(enchantment.maxLevel(),
                            merged(enchantmentItem.getLevel(changed, id), level, enchantment.maxLevel())))));
        }

        enchantmentItem.refreshVanillaLines(changed);

        if (!changed.equals(result)) {
            event.setResult(changed);
        }
    }

    private void withBook(PrepareAnvilEvent event, ItemStack left, EnchantmentItem.BookContents book) {

        // Pase lo que pase, el yunque vanilla no tiene nada que decir de este libro.
        event.setResult(null);

        Optional<CustomEnchantment> found = manager.get(book.enchantId());

        if (found.isEmpty() || left.getAmount() != 1) {
            return;
        }

        CustomEnchantment enchantment = found.get();
        Optional<EnchantmentItem.BookContents> other = enchantmentItem.readBook(left);
        ItemStack result;
        int level;

        if (other.isPresent()) {

            if (!other.get().enchantId().equals(book.enchantId())) {
                return;
            }

            level = merged(other.get().level(), book.level(), enchantment.maxLevel());

            if (level <= other.get().level()) {
                return;
            }

            result = enchantmentItem.createBook(enchantment, level);

        } else {

            if (left.getType() == Material.BOOK || left.getType() == Material.ENCHANTED_BOOK) {
                return;
            }

            int current = enchantmentItem.getLevel(left, enchantment.id());
            level = merged(current, book.level(), enchantment.maxLevel());

            // Un libro que no mejora nada no se gasta: antes uno de nivel I bajaba a I un nivel V.
            if (level <= current) {
                return;
            }

            result = left.clone();

            // apply() valida nivel, categoría y conflictos.
            if (enchantmentItem.apply(result, enchantment, level) != EnchantmentItem.ApplyResult.OK) {
                return;
            }

            String name = event.getView().getRenameText();

            if (name != null && !name.isBlank()) {
                ItemMeta meta = result.getItemMeta();
                String now = meta.hasDisplayName() ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                        .plainText().serialize(meta.displayName()) : "";
                // El cuadro de texto trae el nombre actual: solo cuenta si el jugador lo cambió.
                if (!name.equals(now)) {
                    meta.displayName(Component.text(name));
                    result.setItemMeta(meta);
                }
            }
        }

        event.setResult(result);
        event.getView().setRepairCost(Math.min(MAX_COST, Math.max(1, level) * 2));
    }

    private static Map<Enchantment, Integer> enchants(ItemStack item) {
        return item.getItemMeta() instanceof EnchantmentStorageMeta stored ? stored.getStoredEnchants()
                : item.getEnchantments();
    }

    /** Vuelve a poner en el resultado los niveles que el yunque recortó a su máximo. */
    private static void keepVanillaLevels(ItemStack left, ItemStack right, ItemStack result) {

        Map<Enchantment, Integer> before = enchants(left);
        Map<Enchantment, Integer> after = enchants(result);

        enchants(right).forEach((enchantment, level) -> {

            int now = after.getOrDefault(enchantment, 0);
            int wanted = merged(before.getOrDefault(enchantment, 0), level, enchantment.getMaxLevel());

            // Si el yunque no lo puso (choca con otro), no se pone.
            if (now == 0 || wanted <= now) {
                return;
            }

            ItemMeta meta = result.getItemMeta();
            if (meta instanceof EnchantmentStorageMeta stored) {
                stored.addStoredEnchant(enchantment, wanted, true);
            } else {
                meta.addEnchant(enchantment, wanted, true);
            }
            result.setItemMeta(meta);
        });
    }

    /** La muela quita los encantamientos vanilla: si sus líneas las escribía el plugin, hay que quitarlas. */
    @EventHandler
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {

        ItemStack result = event.getResult();

        if (result != null && !result.getType().isAir()) {
            ItemStack changed = result.clone();
            enchantmentItem.refreshVanillaLines(changed);
            if (!changed.equals(result)) {
                event.setResult(changed);
            }
        }
    }

}
