package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.WorldEvent;
import com.sack.rpgroll.seasons.core.WorldEventManager;
import com.sack.rpgroll.seasons.event.WorldEventEngine;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class WorldEventBrowserGUI extends InventoryGUI {

    static final String ID = "events";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final WorldEventManager worldEventManager;
    private final WorldEventEngine engine;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<WorldEvent> events = List.of();

    public WorldEventBrowserGUI(Player player, WorldEventManager worldEventManager, WorldEventEngine engine,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.world_event_browser.title")), SIZE);
        this.worldEventManager = worldEventManager;
        this.engine = engine;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        events = List.copyOf(worldEventManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < events.size() && i < LIST_SLOTS; i++) {

            WorldEvent event = events.get(i);

            setItem(i, new ItemBuilder(SeasonBrowserGUI.parseMaterial(event.icon()))
                    .setName(ComponentUtils.parse(event.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", event.id()),
                            lang.component("gui.world_event_browser.component_count", "count",
                                    event.components().size()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.world_event_browser.new"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < events.size() && slot < LIST_SLOTS) {
            new WorldEventEditorGUI(player, events.get(slot), worldEventManager, engine, chatPromptManager,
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
        chatPromptManager.prompt(player, lang.raw("gui.world_event_browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (worldEventManager.exists(id)) {
            chatPromptManager.lang().send(player, "gui.world_event_browser.already_exists");
            return;
        }

        worldEventManager.save(new WorldEvent(id, id, "NETHER_STAR", "", 200, List.of()));
    }

}
