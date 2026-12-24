package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Base para GUIs paginadas — mismo patrón usado en el resto de los addons de RPGRoll. */
public abstract class PaginatedGUI extends InventoryGUI {

    protected final int contentSlotsPerPage;
    protected int page = 0;

    private final LangManager lang;
    private final int previousSlot;
    private final int nextSlot;
    private final Map<Integer, Integer> slotToIndex = new HashMap<>();

    protected PaginatedGUI(Player player, LangManager lang, Component title, int size, int contentSlotsPerPage,
            int previousSlot, int nextSlot) {
        super(player, title, size);
        this.lang = lang;
        this.contentSlotsPerPage = contentSlotsPerPage;
        this.previousSlot = previousSlot;
        this.nextSlot = nextSlot;
    }

    /** Vuelve a leer la lista: el menú se abre otra vez tras crear o editar algo. */
    protected abstract void refresh();

    protected abstract int totalItemCount();

    protected abstract void renderItem(int contentSlot, int absoluteIndex);

    protected abstract void renderExtras();

    protected abstract void onItemClick(InventoryClickEvent event, int absoluteIndex);

    protected abstract void onExtraClick(InventoryClickEvent event);

    @Override
    public void build() {

        refresh();
        clear();
        slotToIndex.clear();
        page = Math.min(page, maxPage());

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            setItem(slot, ChatMenus.filler());
        }

        int start = page * contentSlotsPerPage;
        int total = totalItemCount();

        for (int i = 0; i < contentSlotsPerPage; i++) {

            int absoluteIndex = start + i;
            if (absoluteIndex >= total) {
                break;
            }

            renderItem(i, absoluteIndex);
            slotToIndex.put(i, absoluteIndex);
        }

        if (hasPreviousPage()) {
            setItem(previousSlot, arrow("channel.prev_page", ChatMenus.PREVIOUS));
        }

        if (hasNextPage()) {
            setItem(nextSlot, arrow("channel.next_page", ChatMenus.NEXT));
        }

        renderExtras();
    }

    private ItemStack arrow(String nameKey, String model) {
        return ChatMenus.drawn(new ItemBuilder(Material.ARROW)
                .setName(lang.component(nameKey).colorIfAbsent(NamedTextColor.YELLOW)).build(), model);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        int slot = event.getSlot();

        if (slot < contentSlotsPerPage && slotToIndex.containsKey(slot)) {
            onItemClick(event, slotToIndex.get(slot));
            return;
        }

        if (slot == previousSlot) {
            previousPage();
        } else if (slot == nextSlot) {
            nextPage();
        } else {
            onExtraClick(event);
        }
    }

    protected int maxPage() {
        return Math.max(0, (totalItemCount() - 1) / contentSlotsPerPage);
    }

    protected boolean hasNextPage() {
        return page < maxPage();
    }

    protected boolean hasPreviousPage() {
        return page > 0;
    }

    protected void nextPage() {
        if (hasNextPage()) {
            page++;
            build();
        }
    }

    protected void previousPage() {
        if (hasPreviousPage()) {
            page--;
            build();
        }
    }

}
