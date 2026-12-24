package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.CoreMenus;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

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

/** Una lista de administración: 36 por página, por id. Sin páginas no se llegaba a 17 de los rasgos de fábrica. */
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
    private List<T> entries = List.of();
    private int page;

    /** {@code section} es la de sus textos en el idioma: title, click_to_edit, create_new, prompt_new… */
    ContentBrowser(Player player, String background, String section, ChatPromptManager chatPromptManager,
            Supplier<Collection<T>> all) {
        super(player, CoreMenus.title(background, chatPromptManager.lang().component(section + ".title")), SIZE);
        this.section = section;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.all = all;
    }

    abstract Material icon();

    /** La línea que lo resume, encima de «clic para editar». */
    abstract Component summary(T entry);

    abstract void edit(T entry);

    abstract void create(String id);

    /** Lo que se avisa en el botón de crear. */
    Component[] createLore() {
        return new Component[0];
    }

    @Override
    public void build() {

        entries = all.get().stream().sorted(Comparator.comparing(RPGContent::id)).toList();
        page = Math.min(page, Math.max(0, entries.size() - 1) / PAGE);
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CoreMenus.filler());
        }

        for (int i = 0; i < PAGE && page * PAGE + i < entries.size(); i++) {
            T entry = entries.get(page * PAGE + i);
            setItem(i, new ItemBuilder(icon())
                    .setName(Component.text(entry.id(), NamedTextColor.YELLOW))
                    .setLore(summary(entry), lang.component(section + ".click_to_edit"))
                    .build());
        }

        if (page > 0) {
            setItem(PREV_SLOT, arrow("previous", "content_browser_gui.previous_page"));
        }
        if (hasNext()) {
            setItem(NEXT_SLOT, arrow("next", "content_browser_gui.next_page"));
        }

        setItem(NEW_SLOT, CoreMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component(section + ".create_new"))
                .setLore(createLore())
                .build()));

        setItem(BACK_SLOT, CoreMenus.button(ItemBuilder.createCancelButton(lang.raw(section + ".close_button"))));
    }

    private ItemStack arrow(String model, String key) {
        return CoreMenus.drawn(new ItemBuilder(Material.ARROW).setName(lang.component(key)).build(), model);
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
            close();
        }
    }

    private void promptNew() {
        chatPromptManager.prompt(player, lang.raw(section + ".prompt_new"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (all.get().stream().anyMatch(entry -> entry.id().equals(id))) {
                        lang.send(player, section + ".already_exists");
                    } else {
                        create(id);
                    }
                }));
    }
}
