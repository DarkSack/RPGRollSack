package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.CalendarManager;
import com.sack.rpgroll.seasons.core.SeasonCalendar;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class CalendarBrowserGUI extends InventoryGUI {

    static final String ID = "calendars";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final CalendarManager calendarManager;
    private final SeasonManager seasonManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<SeasonCalendar> calendars = List.of();

    public CalendarBrowserGUI(Player player, CalendarManager calendarManager, SeasonManager seasonManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID, chatPromptManager.lang().component("gui.calendar_browser.title")), SIZE);
        this.calendarManager = calendarManager;
        this.seasonManager = seasonManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        calendars = List.copyOf(calendarManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < calendars.size() && i < LIST_SLOTS; i++) {

            SeasonCalendar calendar = calendars.get(i);

            setItem(i, new ItemBuilder(Material.CLOCK)
                    .setName(ComponentUtils.parse(calendar.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", calendar.id()),
                            lang.component("gui.calendar_browser.season_count", "count", calendar.seasonIds().size()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.calendar_browser.new"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < calendars.size() && slot < LIST_SLOTS) {
            new CalendarEditorGUI(player, calendars.get(slot), calendarManager, seasonManager, chatPromptManager,
                    this::open).open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        LangManager lang = chatPromptManager.lang();
        chatPromptManager.prompt(player, lang.raw("gui.calendar_browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (calendarManager.exists(id)) {
            chatPromptManager.lang().send(player, "gui.calendar_browser.already_exists");
            return;
        }

        calendarManager.save(new SeasonCalendar(id, id, "", List.of()));
    }

}
