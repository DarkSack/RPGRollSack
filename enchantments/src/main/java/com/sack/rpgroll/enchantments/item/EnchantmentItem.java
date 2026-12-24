package com.sack.rpgroll.enchantments.item;

import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantCategory;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.util.Descriptions;
import com.sack.rpgroll.enchantments.util.RomanNumerals;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lee y escribe los encantamientos custom de un ItemStack. El dato real
 * vive en el PersistentDataContainer (a prueba de renombrar con yunque);
 * el lore es solo una representación visual que se reconstruye a partir
 * de ese dato — por eso también se guarda cuántas líneas de lore ocupa el
 * bloque actual, para poder reemplazarlo sin tocar el resto del lore del
 * ítem (ej. el de un sistema de crates u otro addon).
 */
public class EnchantmentItem {

    private static final String ENTRY_SEPARATOR = ";";
    private static final String KEY_VALUE_SEPARATOR = ":";

    private final EnchantmentManager manager;
    private final NamespacedKey dataKey;
    private final NamespacedKey loreCountKey;
    private final NamespacedKey hiddenKey;
    private final NamespacedKey bookIdKey;
    private final NamespacedKey bookLevelKey;

    public EnchantmentItem(Plugin plugin, EnchantmentManager manager) {
        this.manager = manager;
        this.dataKey = new NamespacedKey(plugin, "custom-enchantments");
        this.loreCountKey = new NamespacedKey(plugin, "custom-enchantments-lore-count");
        this.hiddenKey = new NamespacedKey(plugin, "vanilla-lines");
        this.bookIdKey = new NamespacedKey(plugin, "custom-enchant-book-id");
        this.bookLevelKey = new NamespacedKey(plugin, "custom-enchant-book-level");
    }

    /**
     * Libro encantado "portador" — no aplica nada él mismo, solo guarda qué encantamiento/nivel
     * ofrece en su PDC. Combinarlo con un ítem compatible en un yunque ({@code AnvilEnchantListener})
     * es lo que efectivamente llama a {@link #apply}.
     */
    public ItemStack createBook(CustomEnchantment enchantment, int level) {

        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();

        meta.displayName(ComponentUtils.parse(enchantment.displayName())
                .append(net.kyori.adventure.text.Component.text(" " + RomanNumerals.of(level), NamedTextColor.GRAY)).decoration(TextDecoration.ITALIC, false));

        meta.getPersistentDataContainer().set(bookIdKey, PersistentDataType.STRING, enchantment.id());
        meta.getPersistentDataContainer().set(bookLevelKey, PersistentDataType.INTEGER, level);

        meta.lore(Descriptions.of(enchantment, level));

        book.setItemMeta(meta);
        return book;
    }

    public boolean isBook(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(bookIdKey, PersistentDataType.STRING);
    }

    /** @return el {id, nivel} guardado en el libro, o vacío si {@code item} no es uno de estos libros. */
    public Optional<BookContents> readBook(ItemStack item) {

        if (!isBook(item)) {
            return Optional.empty();
        }

        var pdc = item.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(bookIdKey, PersistentDataType.STRING);
        Integer level = pdc.get(bookLevelKey, PersistentDataType.INTEGER);

        if (id == null || level == null) {
            return Optional.empty();
        }

        return Optional.of(new BookContents(id, level));
    }

    public record BookContents(String enchantId, int level) {
    }

    public enum ApplyResult {
        OK,
        LEVEL_TOO_HIGH,
        CONFLICT,
        CATEGORY_NOT_ALLOWED
    }

    public ApplyResult apply(ItemStack item, CustomEnchantment enchantment, int level) {

        if (level < 1 || level > enchantment.maxLevel()) {
            return ApplyResult.LEVEL_TOO_HIGH;
        }

        if (!isCategoryAllowed(item, enchantment)) {
            return ApplyResult.CATEGORY_NOT_ALLOWED;
        }

        if (hasConflict(item, enchantment)) {
            return ApplyResult.CONFLICT;
        }

        Map<String, Integer> current = getAll(item);
        current.put(enchantment.id(), level);
        write(item, current);

        return ApplyResult.OK;
    }

    public boolean remove(ItemStack item, String enchantId) {

        Map<String, Integer> current = getAll(item);

        if (current.remove(enchantId) == null) {
            return false;
        }

        write(item, current);
        return true;
    }

    public int getLevel(ItemStack item, String enchantId) {
        return getAll(item).getOrDefault(enchantId, 0);
    }

    public Map<String, Integer> getAll(ItemStack item) {

        Map<String, Integer> result = new LinkedHashMap<>();

        if (item == null || item.getType().isAir()) {
            return result;
        }

        // La vista de solo lectura no copia el ítem entero: esto se consulta en cada golpe y cada paso.
        String raw = item.getPersistentDataContainer().get(dataKey, PersistentDataType.STRING);

        if (raw == null || raw.isBlank()) {
            return result;
        }

        for (String entry : raw.split(ENTRY_SEPARATOR)) {

            String[] parts = entry.split(KEY_VALUE_SEPARATOR);
            if (parts.length != 2) {
                continue;
            }

            try {
                result.put(parts[0], Integer.parseInt(parts[1]));
            } catch (NumberFormatException ignored) {
            }
        }

        return result;
    }

    public boolean hasConflict(ItemStack item, CustomEnchantment enchantment) {

        for (String existingId : getAll(item).keySet()) {

            if (enchantment.conflicts().stream().anyMatch(c -> c.equalsIgnoreCase(existingId))) {
                return true;
            }

            Optional<CustomEnchantment> existing = manager.get(existingId);

            if (existing.isPresent()
                    && existing.get().conflicts().stream().anyMatch(c -> c.equalsIgnoreCase(enchantment.id()))) {
                return true;
            }
        }

        return false;
    }

    private static final List<java.util.function.Function<ItemStack, java.util.Set<EnchantCategory>>> CATEGORY_PROVIDERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * Otro plugin dice a qué categorías pertenecen sus ítems aunque su material no lo diga (una vara
     * de RPGRoll-Items sobre BREEZE_ROD es un arma). Devuelve un conjunto vacío para los ítems ajenos.
     */
    public static void addCategoryProvider(java.util.function.Function<ItemStack, java.util.Set<EnchantCategory>> provider) {
        CATEGORY_PROVIDERS.add(provider);
    }

    /** Si el ítem es de la categoría: por su material o porque lo dice el plugin que lo creó. */
    public static boolean isOf(ItemStack item, EnchantCategory category) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        if (category.matches(item.getType())) {
            return true;
        }
        for (var provider : CATEGORY_PROVIDERS) {
            java.util.Set<EnchantCategory> extra = provider.apply(item);
            if (extra != null && (extra.contains(category) || category == EnchantCategory.ANY && !extra.isEmpty())) {
                return true;
            }
        }
        return false;
    }

    public boolean isCategoryAllowed(ItemStack item, CustomEnchantment enchantment) {

        if (!enchantment.allowedItems().isEmpty()) {
            return enchantment.allowedItems().contains(item.getType());
        }

        if (enchantment.categories().isEmpty()) {
            return true;
        }

        for (EnchantCategory category : enchantment.categories()) {
            if (isOf(item, category)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Vuelve a poner las líneas de encantamientos e infusiones después de que otro plugin haya rehecho
     * todo el lore (RPGRoll-Items lo hace al gastar durabilidad, mejorar o engarzar).
     */
    public void refreshLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(loreCountKey, PersistentDataType.INTEGER, 0);
        rebuildLore(meta, getAll(item));
        item.setItemMeta(meta);
    }

    /** Rehace las líneas propias del lore con lo que el ítem lleva ahora (tras cambiar una infusión). */
    public void redrawLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        rebuildLore(meta, getAll(item));
        item.setItemMeta(meta);
    }

    /** Hasta aquí sabe escribir el cliente el nivel de un encantamiento vanilla; por encima sale "enchantment.level.11". */
    private static final int CLIENT_NUMERALS = 10;

    /**
     * Tras cambiar los encantamientos vanilla de un ítem: si alguno pasa de X, sus líneas las escribe el
     * plugin; si ya no pasa ninguno, vuelven las del juego. No toca los demás ítems.
     */
    public void refreshVanillaLines(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        if (item.getPersistentDataContainer().has(hiddenKey, PersistentDataType.BYTE)
                || beyondClient(item.getItemMeta())) {
            redrawLore(item);
        }
    }

    private static boolean beyondClient(ItemMeta meta) {
        return meta.getEnchants().values().stream().anyMatch(level -> level > CLIENT_NUMERALS);
    }

    private List<Component> vanillaLines(ItemMeta meta) {

        var pdc = meta.getPersistentDataContainer();
        List<Component> lines = new ArrayList<>();

        if (beyondClient(meta)) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            pdc.set(hiddenKey, PersistentDataType.BYTE, (byte) 1);
            meta.getEnchants().forEach((enchantment, level) -> lines.add(enchantment.description()
                    .append(Component.text(" " + RomanNumerals.of(level)))
                    .color(enchantment.isCursed() ? NamedTextColor.RED : NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)));
        } else if (pdc.has(hiddenKey, PersistentDataType.BYTE)) {
            meta.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
            pdc.remove(hiddenKey);
        }

        return lines;
    }

    private java.util.function.Function<ItemMeta, List<Component>> extraLore = meta -> List.of();

    /** Líneas que van tras los encantamientos (las infusiones del Infusor). */
    public void extraLore(java.util.function.Function<ItemMeta, List<Component>> extraLore) {
        this.extraLore = extraLore;
    }

    private void write(ItemStack item, Map<String, Integer> enchantments) {

        ItemMeta meta = item.getItemMeta();

        StringBuilder raw = new StringBuilder();
        for (var entry : enchantments.entrySet()) {
            if (!raw.isEmpty()) {
                raw.append(ENTRY_SEPARATOR);
            }
            raw.append(entry.getKey()).append(KEY_VALUE_SEPARATOR).append(entry.getValue());
        }

        meta.getPersistentDataContainer().set(dataKey, PersistentDataType.STRING, raw.toString());
        rebuildLore(meta, enchantments);

        item.setItemMeta(meta);
    }

    private void rebuildLore(ItemMeta meta, Map<String, Integer> enchantments) {

        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();

        Integer previousCount = meta.getPersistentDataContainer().get(loreCountKey, PersistentDataType.INTEGER);
        int toRemove = previousCount != null ? previousCount : 0;

        for (int i = 0; i < toRemove && !lore.isEmpty(); i++) {
            lore.remove(0);
        }

        List<Component> block = new ArrayList<>(vanillaLines(meta));

        for (var entry : enchantments.entrySet()) {

            String displayName = manager.get(entry.getKey())
                    .map(CustomEnchantment::displayName)
                    .orElse(entry.getKey());

            block.add(ComponentUtils.parse(displayName)
                    .append(Component.text(" " + RomanNumerals.of(entry.getValue()), NamedTextColor.GRAY))
                    .decoration(TextDecoration.ITALIC, false));
        }
        block.addAll(extraLore.apply(meta));

        lore.addAll(0, block);

        meta.lore(lore);
        meta.getPersistentDataContainer().set(loreCountKey, PersistentDataType.INTEGER, block.size());
    }

}
