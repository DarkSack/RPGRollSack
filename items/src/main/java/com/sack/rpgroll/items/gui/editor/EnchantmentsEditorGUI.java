package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/** Editor de encantamientos vanilla + RPGRoll-Enchantments (custom). */
public class EnchantmentsEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "encantamientos";
    public static final int SIZE = 54;
    public static final int VANILLA_START = 0;
    private static final int VANILLA_ROWS_SLOTS = 18;
    public static final int ADD_VANILLA_SLOT = 26;

    public static final int CUSTOM_START = 27;
    private static final int CUSTOM_ROWS_SLOTS = 17; // la 18 es el botón de agregar
    public static final int ADD_CUSTOM_SLOT = 44;

    public static final int BACK_SLOT = 49;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;
    private List<String> vanillaKeys = List.of();
    private List<String> customKeys = List.of();

    public EnchantmentsEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND,
                session.chatPromptManager.lang().component("editor.enchantments.title", "id", session.original.id())),
                SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void refreshKeys() {
        vanillaKeys = new ArrayList<>(session.vanillaEnchantments.keySet());
        customKeys = new ArrayList<>(session.customEnchantments.keySet());
    }

    @Override
    public void build() {

        refreshKeys();

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        // Fila 18-26 separa "vanilla" de "RPGRoll-Enchantments"; 45-53 es la
        // fila de control (solo Volver acá).
        for (int slot = 18; slot <= 26; slot++) {
            setItem(slot, ItemMenus.pane(Material.PURPLE_STAINED_GLASS_PANE,
                    lang.component("editor.enchantments.custom_section")));
        }
        for (int slot = 45; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        for (int i = 0; i < vanillaKeys.size() && i < VANILLA_ROWS_SLOTS; i++) {

            String key = vanillaKeys.get(i);
            int level = session.vanillaEnchantments.get(key);

            setItem(VANILLA_START + i, new ItemBuilder(Material.ENCHANTED_BOOK)
                    .setName(Component.text(key + " " + level, NamedTextColor.AQUA))
                    .setLore(lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_VANILLA_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.enchantments.add_vanilla"))
                .build()));

        for (int i = 0; i < customKeys.size() && i < CUSTOM_ROWS_SLOTS; i++) {

            String key = customKeys.get(i);
            int level = session.customEnchantments.get(key);

            setItem(CUSTOM_START + i, new ItemBuilder(Material.BOOK)
                    .setName(Component.text(key + " " + level, NamedTextColor.LIGHT_PURPLE))
                    .setLore(lang.component("editor.enchantments.custom_section").color(NamedTextColor.DARK_GRAY),
                            lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_CUSTOM_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.enchantments.add_custom"))
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot >= VANILLA_START && slot < VANILLA_START + vanillaKeys.size() && slot < VANILLA_ROWS_SLOTS) {

            if (event.isShiftClick()) {
                session.vanillaEnchantments.remove(vanillaKeys.get(slot - VANILLA_START));
                build();
            }
            return;
        }

        if (slot == ADD_VANILLA_SLOT) {
            promptAdd(true);
            return;
        }

        if (slot >= CUSTOM_START && slot < CUSTOM_START + customKeys.size() && slot - CUSTOM_START < CUSTOM_ROWS_SLOTS) {

            if (event.isShiftClick()) {
                session.customEnchantments.remove(customKeys.get(slot - CUSTOM_START));
                build();
            }
            return;
        }

        if (slot == ADD_CUSTOM_SLOT) {
            promptAdd(false);
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAdd(boolean vanilla) {
        session.chatPromptManager.prompt(player,
                lang.raw("editor.enchantments.prompt_add", "example", vanilla
                        ? lang.raw("editor.enchantments.example_vanilla")
                        : lang.raw("editor.enchantments.example_custom")),
                value -> ChatFormats.read(player, lang, value,
                        line -> ChatFormats.enchantment(line, vanilla ? EnchantmentsEditorGUI::isVanilla : id -> true),
                        enchantment -> (vanilla ? session.vanillaEnchantments : session.customEnchantments)
                                .put(enchantment.getKey(), enchantment.getValue())));
    }

    private static boolean isVanilla(String id) {
        NamespacedKey key = NamespacedKey.fromString(id.toLowerCase(Locale.ROOT));
        return key != null && Registry.ENCHANTMENT.get(key) != null;
    }
}
