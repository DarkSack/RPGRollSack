package com.sack.rpgroll.npcs.gui;

import com.sack.rpgroll.common.menu.MenuAction;
import com.sack.rpgroll.common.menu.MenuAction.ActionType;
import com.sack.rpgroll.common.menu.MenuDefinition;
import com.sack.rpgroll.common.menu.MenuItem;

import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.npcs.core.NpcMenuManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editor de un menú de NPC — título/filas, y sus ítems clickeables. Cada
 * ítem se agrega vía una sintaxis compacta de una línea; las acciones de
 * cada ítem se agregan igual, una condición por vez.
 */
public class NpcMenuEditorGUI extends InventoryGUI {

    static final String ID = "menu";
    static final int SIZE = 54;
    static final int TITLE_SLOT = 0;
    static final int ROWS_SLOT = 1;
    static final int ITEMS_START = 9;
    static final int CONTENT_SLOTS = 36;
    static final int ADD_ITEM_SLOT = 49;
    static final int BACK_SLOT = 53;

    private final NpcMenuManager menuManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager langManager;
    private final Runnable onBack;
    private MenuDefinition current;

    public NpcMenuEditorGUI(Player player, MenuDefinition definition, NpcMenuManager menuManager,
            ChatPromptManager chatPromptManager, LangManager langManager, Runnable onBack) {
        super(player, NpcsMenus.title(ID, langManager.component("menu.editor.title", "id", definition.id())), SIZE);
        this.current = definition;
        this.menuManager = menuManager;
        this.chatPromptManager = chatPromptManager;
        this.langManager = langManager;
        this.onBack = onBack;
    }

    private void replace(MenuDefinition updated) {
        current = updated;
        menuManager.save(current);
        build();
    }

    /** Cambia lo que el editor enseña y conserva lo que no: el relleno y el fondo. */
    static MenuDefinition with(MenuDefinition menu, String title, int rows, List<MenuItem> items) {
        return new MenuDefinition(menu.id(), title, rows, items, menu.filler(), menu.background());
    }

    /** Conserva el permiso y el modelo, que el editor no enseña. */
    static MenuItem withAction(MenuItem item, MenuAction action) {
        List<MenuAction> actions = new ArrayList<>(item.actions());
        actions.add(action);
        return new MenuItem(item.slot(), item.material(), item.displayName(), item.lore(), actions, item.permission(),
                item.model());
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, NpcsMenus.filler());
        }

        setItem(TITLE_SLOT, NpcsMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(ComponentUtils.parse(langManager.raw("menu.editor.title_label", "title", current.title()))
                        .colorIfAbsent(NamedTextColor.YELLOW))
                .setLore(langManager.component("menu.editor.title_hint"))
                .build()));

        setItem(ROWS_SLOT, NpcsMenus.button(new ItemBuilder(Material.CHEST)
                .setName(langManager.component("menu.editor.rows_label", "rows", current.rows()))
                .setLore(langManager.component("menu.editor.rows_hint"))
                .build()));

        List<MenuItem> items = current.items();

        for (int i = 0; i < items.size() && i < CONTENT_SLOTS; i++) {

            MenuItem item = items.get(i);

            setItem(ITEMS_START + i, new ItemBuilder(resolveMaterial(item.material()))
                    .setName(ComponentUtils.parse(item.displayName().isBlank() ? item.material() : item.displayName())
                            .colorIfAbsent(NamedTextColor.WHITE))
                    .setLore(langManager.component("menu.editor.item_lore",
                            "slot", item.slot(), "count", item.actions().size()),
                            langManager.component("menu.editor.item_hint"))
                    .build());
        }

        setItem(ADD_ITEM_SLOT, NpcsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(langManager.component("menu.editor.add_item"))
                .build()));

        setItem(BACK_SLOT, NpcsMenus.button(ItemBuilder.createCancelButton(langManager.raw("menu.editor.back"))));
    }

    private Material resolveMaterial(String name) {
        try {
            return Material.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.PAPER;
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        ClickType click = event.getClick();

        if (slot == TITLE_SLOT) {
            chatPromptManager.prompt(player, langManager.raw("menu.editor.prompt_title"),
                    value -> replace(with(current, value, current.rows(), current.items())));
            return;
        }

        if (slot == ROWS_SLOT) {
            int delta = click == ClickType.RIGHT ? -1 : 1;
            replace(with(current, current.title(), current.rows() + delta, current.items()));
            return;
        }

        if (slot >= ITEMS_START && slot < ITEMS_START + Math.min(current.items().size(), CONTENT_SLOTS)) {

            int index = slot - ITEMS_START;

            if (event.isShiftClick()) {
                List<MenuItem> updated = new ArrayList<>(current.items());
                updated.remove(index);
                replace(with(current, current.title(), current.rows(), updated));
                return;
            }

            promptAddAction(index);
            return;
        }

        if (slot == ADD_ITEM_SLOT) {
            promptAddItem();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAddItem() {
        chatPromptManager.prompt(player, langManager.raw("menu.editor.prompt_item"), value -> {

            String[] parts = value.split(";", 3);

            if (parts.length < 2) {
                langManager.send(player, "menu.editor.invalid_format");
                return;
            }

            int slotNumber;
            try {
                slotNumber = Integer.parseInt(parts[0].trim());
            } catch (NumberFormatException e) {
                langManager.send(player, "menu.editor.invalid_slot_number");
                return;
            }

            String material = parts[1].trim().toUpperCase(Locale.ROOT);
            String name = parts.length > 2 ? parts[2].trim() : "";

            List<MenuItem> updated = new ArrayList<>(current.items());
            updated.add(new MenuItem(slotNumber, material, name, List.of(), List.of()));

            replace(with(current, current.title(), current.rows(), updated));
        });
    }

    private void promptAddAction(int itemIndex) {
        chatPromptManager.prompt(player,
                langManager.raw("menu.editor.prompt_action", "types",
                        String.join(", ", java.util.Arrays.stream(ActionType.values()).map(Enum::name).toList())),
                value -> {

                    String[] parts = value.split(";", 2);

                    if (parts.length < 2) {
                        langManager.send(player, "menu.editor.invalid_format");
                        return;
                    }

                    ActionType type;
                    try {
                        type = ActionType.valueOf(parts[0].trim().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        langManager.send(player, "menu.editor.invalid_action_type");
                        return;
                    }

                    List<MenuItem> items = new ArrayList<>(current.items());
                    MenuItem item = items.get(itemIndex);

                    items.set(itemIndex, withAction(item, new MenuAction(type, parts[1].trim())));

                    replace(with(current, current.title(), current.rows(), items));
                });
    }

}
