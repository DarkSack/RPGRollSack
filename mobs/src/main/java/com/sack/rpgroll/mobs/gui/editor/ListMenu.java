package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.mobs.gui.MobMenus;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** Un editor que es una lista: 36 por página y un botón para añadir. Sin páginas no se llegaba a los siguientes. */
abstract class ListMenu extends EditorMenu {

    static final int SIZE = 45;
    static final int PAGE = 36;
    static final int PREV_SLOT = 36;
    static final int ADD_SLOT = 40;
    static final int NEXT_SLOT = 43;
    static final int BACK_SLOT = 44;

    private final String addKey;
    private final String[] addHints;
    private int page;

    /** {@code addKey} y {@code addHints} son el nombre y las líneas del botón de añadir. */
    ListMenu(Player player, String background, Component title, ChatPromptManager prompts, Runnable onBack,
            String addKey, String... addHints) {
        super(player, background, title, SIZE, BACK_SLOT, prompts, onBack);
        this.addKey = addKey;
        this.addHints = addHints;
    }

    abstract int count();

    abstract ItemStack icon(int index);

    abstract void clickEntry(InventoryClickEvent event, int index);

    abstract void add();

    @Override
    final void draw() {
        page = Math.min(page, Math.max(0, count() - 1) / PAGE);
        for (int i = 0; i < PAGE && page * PAGE + i < count(); i++) {
            setItem(i, icon(page * PAGE + i));
        }
        if (page > 0) {
            setItem(PREV_SLOT, MobMenus.drawn(item(Material.ARROW, lang.component("gui.common.prev_page")), "previous"));
        }
        if (hasNext()) {
            setItem(NEXT_SLOT, MobMenus.drawn(item(Material.ARROW, lang.component("gui.common.next_page")), "next"));
        }
        Component[] lore = new Component[addHints.length];
        for (int i = 0; i < lore.length; i++) {
            lore[i] = lang.component(addHints[i]);
        }
        button(ADD_SLOT, Material.EMERALD, lang.component(addKey), lore);
    }

    private boolean hasNext() {
        return (page + 1) * PAGE < count();
    }

    @Override
    final void click(InventoryClickEvent event, int slot) {
        if (slot < PAGE) {
            if (page * PAGE + slot < count()) {
                clickEntry(event, page * PAGE + slot);
            }
        } else if (slot == PREV_SLOT && page > 0) {
            page--;
            build();
        } else if (slot == NEXT_SLOT && hasNext()) {
            page++;
            build();
        } else if (slot == ADD_SLOT) {
            add();
        }
    }
}
