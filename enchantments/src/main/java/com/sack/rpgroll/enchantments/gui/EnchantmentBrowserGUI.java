package com.sack.rpgroll.enchantments.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantEffect;
import com.sack.rpgroll.enchantments.core.EnchantEffectType;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.util.Descriptions;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class EnchantmentBrowserGUI extends InventoryGUI {

    static final String ID = "enchantments";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;
    private static final int PREV_SLOT = 38;
    private static final int NEXT_SLOT = 42;
    static final int PER_PAGE = 36;

    private int page;

    private final EnchantmentManager enchantmentManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<CustomEnchantment> enchantments;

    public EnchantmentBrowserGUI(Player player, EnchantmentManager enchantmentManager,
            ChatPromptManager chatPromptManager) {
        super(player, EnchantMenus.title(ID, chatPromptManager.lang().component("enchantment_browser_gui.title")), SIZE);
        this.enchantmentManager = enchantmentManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
    }

    private static Component plain(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public void build() {

        // El menú se abre otra vez tras crear o editar algo: la lista se vuelve a leer.
        enchantments = List.copyOf(enchantmentManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EnchantMenus.filler());
        }

        page = Math.max(0, Math.min(page, (enchantments.size() - 1) / PER_PAGE));

        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < enchantments.size(); i++) {

            CustomEnchantment enchantment = enchantments.get(page * PER_PAGE + i);

            List<Component> lore = new ArrayList<>();
            lore.add(Component.text(enchantment.id(), NamedTextColor.DARK_GRAY));
            lore.addAll(Descriptions.of(enchantment, enchantment.maxLevel()));
            lore.add(lang.component("enchantment_browser_gui.entry_lore_line1",
                    "rarity", enchantment.rarity(), "max_level", enchantment.maxLevel()));
            lore.add(lang.component("enchantment_browser_gui.entry_lore_line2"));

            setItem(i, new ItemBuilder(Material.ENCHANTED_BOOK)
                    .setName(plain(ComponentUtils.parse(enchantment.displayName())
                            .colorIfAbsent(enchantment.rarity().color())))
                    .setLore(lore.stream().map(EnchantmentBrowserGUI::plain).toList())
                    .build());
        }

        if (page > 0) {
            setItem(PREV_SLOT, EnchantMenus.arrow(lang, false));
        }
        if ((page + 1) * PER_PAGE < enchantments.size()) {
            setItem(NEXT_SLOT, EnchantMenus.arrow(lang, true));
        }

        setItem(NEW_SLOT, EnchantMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("enchantment_browser_gui.create_new"))
                .build()));

        setItem(BACK_SLOT, EnchantMenus.button(
                ItemBuilder.createCancelButton(lang.raw("enchantment_browser_gui.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot >= 0 && slot < PER_PAGE && page * PER_PAGE + slot < enchantments.size()) {
            new EnchantmentEditorGUI(player, enchantments.get(page * PER_PAGE + slot), enchantmentManager, chatPromptManager,
                    this::open).open();
            return;
        }

        if (slot == PREV_SLOT && page > 0 || slot == NEXT_SLOT && (page + 1) * PER_PAGE < enchantments.size()) {
            page += slot == PREV_SLOT ? -1 : 1;
            build();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            close();
        }
    }

    private void promptNew() {
        chatPromptManager.prompt(player, lang.raw("enchantment_browser_gui.prompt_new"), value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (!id.matches("[a-z0-9][a-z0-9_-]*")) { // es también el nombre del archivo
                lang.send(player, "enchantment_browser_gui.invalid_id");
                return;
            }

            if (enchantmentManager.exists(id)) {
                lang.send(player, "enchantment_browser_gui.already_exists");
                return;
            }

            CustomEnchantment enchantment = new CustomEnchantment(id, id, null, Set.of(), List.of(), 1, Map.of(),
                    List.of(), Set.of(), List.of(), 100,
                    List.of(new EnchantEffect(EnchantEffectType.MESSAGE, Map.of("value", "&7¡El encantamiento activó!"))));

            enchantmentManager.save(enchantment);
        });
    }

}
