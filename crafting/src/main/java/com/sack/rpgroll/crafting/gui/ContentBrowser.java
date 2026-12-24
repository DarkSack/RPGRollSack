package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import java.util.ArrayList;

/** Una lista de administración: 36 por página, por id. Sin páginas no se llegaba a los siguientes. */
abstract class ContentBrowser<T extends RPGContent> extends InventoryGUI {

    static final int SIZE = 45;
    static final int PAGE = 36;
    static final int PREV_SLOT = 36;
    static final int NEW_SLOT = 40;
    static final int NEXT_SLOT = 43;
    static final int BACK_SLOT = 44;

    final ChatPromptManager chatPromptManager;
    final LangManager lang;
    private final String section;
    private final Supplier<Collection<T>> all;
    private final Runnable onBack;
    private List<T> entries = List.of();
    private int page;

    /** {@code section} da sus textos: browser_title, create_new, prompt_new_id y already_exists. */
    ContentBrowser(Player player, String background, String section, ChatPromptManager chatPromptManager,
            Supplier<Collection<T>> all, Runnable onBack) {
        super(player, CraftingMenus.title(background, ComponentUtils.parseWithDefault(
                chatPromptManager.lang().raw(section + ".browser_title"), NamedTextColor.GOLD)), SIZE);
        this.section = section;
        this.onBack = onBack;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.all = all;
    }

    abstract String name(T entry);

    String newId(String line) {
        return ChatFormats.id(line);
    }

    abstract Material icon(T entry);

    /** Las líneas que lo resumen, entre su id y «clic para editar». */
    abstract List<String> summary(T entry);

    abstract void edit(T entry);

    abstract void create(String id);

    @Override
    public void build() {

        entries = all.get().stream().sorted(Comparator.comparing(RPGContent::id)).toList();
        page = Math.min(page, Math.max(0, entries.size() - 1) / PAGE);
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CraftingMenus.filler());
        }

        for (int i = 0; i < PAGE && page * PAGE + i < entries.size(); i++) {
            T entry = entries.get(page * PAGE + i);
            List<Component> lore = new ArrayList<>();
            if (!name(entry).equals(entry.id())) {
                lore.add(ComponentUtils.parseWithDefault(lang.raw("gui.common.id_lore", "id", entry.id()),
                        NamedTextColor.GRAY));
            }
            summary(entry).forEach(line -> lore.add(ComponentUtils.parseWithDefault(line, NamedTextColor.GRAY)));
            lore.add(ComponentUtils.parseWithDefault(lang.raw("gui.common.click_edit"), NamedTextColor.YELLOW));
            setItem(i, new ItemBuilder(icon(entry))
                    .setName(ComponentUtils.parseWithDefault(name(entry), NamedTextColor.YELLOW))
                    .setLore(lore)
                    .build());
        }

        if (page > 0) {
            setItem(PREV_SLOT, arrow("previous", "gui.common.prev_page"));
        }
        if (hasNext()) {
            setItem(NEXT_SLOT, arrow("next", "gui.common.next_page"));
        }

        setItem(NEW_SLOT, CraftingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(ComponentUtils.parseWithDefault(lang.raw(section + ".create_new"), NamedTextColor.GREEN))
                .build()));

        setItem(BACK_SLOT, CraftingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    private ItemStack arrow(String model, String key) {
        return CraftingMenus.drawn(new ItemBuilder(Material.ARROW)
                .setName(ComponentUtils.parseWithDefault(lang.raw(key), NamedTextColor.GRAY)).build(), model);
    }

    private boolean hasNext() {
        return (page + 1) * PAGE < entries.size();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < PAGE) {
            if (page * PAGE + slot < entries.size()) {
                edit(entries.get(page * PAGE + slot));
            }
        } else if (slot == PREV_SLOT && page > 0) {
            page--;
            build();
        } else if (slot == NEXT_SLOT && hasNext()) {
            page++;
            build();
        } else if (slot == NEW_SLOT) {
            promptNew();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        MenuPrompts.ask(chatPromptManager, player, section + ".prompt_new_id", this::newId, id -> {
            if (all.get().stream().anyMatch(entry -> entry.id().equals(id))) {
                tell(section + ".already_exists");
            } else {
                create(id);
            }
        });
    }

    void tell(String key) {
        player.sendMessage(ComponentUtils.parseWithDefault(lang.raw(key), NamedTextColor.RED));
    }
}
