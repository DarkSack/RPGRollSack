package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.WorldEvent;
import com.sack.rpgroll.seasons.core.WorldEventManager;
import com.sack.rpgroll.seasons.event.WorldEventEngine;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

public class WorldEventEditorGUI extends InventoryGUI {

    static final String ID = "event";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int ICON_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int DURATION_SLOT = 13;
    static final int TEST_SLOT = 14;
    static final int COMPONENTS_SLOT = 22;
    static final int BACK_SLOT = 40;

    private final WorldEventManager worldEventManager;
    private final WorldEventEngine engine;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private WorldEvent current;

    public WorldEventEditorGUI(Player player, WorldEvent event, WorldEventManager worldEventManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        this(player, event, worldEventManager, null, chatPromptManager, onBack);
    }

    public WorldEventEditorGUI(Player player, WorldEvent event, WorldEventManager worldEventManager,
            WorldEventEngine engine, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.world_event_editor.title", "id", event.id())), SIZE);
        this.current = event;
        this.worldEventManager = worldEventManager;
        this.engine = engine;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(WorldEvent updated) {
        current = updated;
        worldEventManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        setItem(NAME_SLOT, SeasonsMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.common.name_label", "name", current.displayName())).build()));

        setItem(ICON_SLOT, SeasonsMenus.button(new ItemBuilder(SeasonBrowserGUI.parseMaterial(current.icon()))
                .setName(lang.component("gui.common.icon_label", "icon", current.icon())).build()));

        setItem(DESCRIPTION_SLOT, SeasonsMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(SeasonsMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(DURATION_SLOT, SeasonsMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(lang.component("gui.world_event_editor.duration_label", "ticks", current.durationTicks()))
                .setLore(lang.component("gui.world_event_editor.duration_lore")).build()));

        setItem(TEST_SLOT, SeasonsMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(lang.component("gui.world_event_editor.test"))
                .setLore(engine == null
                        ? lang.component("gui.world_event_editor.test_unavailable")
                        : lang.component("gui.world_event_editor.test_lore"))
                .build()));

        setItem(COMPONENTS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.COMMAND_BLOCK)
                .setName(lang.component("gui.world_event_editor.components_label", "count",
                        current.components().size()))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.common.prompt_name"), value -> replace(
                    new WorldEvent(current.id(), value, current.icon(), current.description(),
                            current.durationTicks(), current.components())));
            return;
        }

        if (slot == ICON_SLOT) {
            chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.common.prompt_icon"),
                    value -> ChatFormats.read(player, chatPromptManager.lang(), value, ChatFormats::icon,
                            icon -> replace(new WorldEvent(current.id(), current.displayName(), icon,
                                    current.description(), current.durationTicks(), current.components()))));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.common.prompt_description", value -> replace(
                    new WorldEvent(current.id(), current.displayName(), current.icon(), value,
                            current.durationTicks(), current.components())));
            return;
        }

        if (slot == DURATION_SLOT) {
            replace(new WorldEvent(current.id(), current.displayName(), current.icon(), current.description(),
                    Math.max(0, current.durationTicks() + sign * 100), current.components()));
            return;
        }

        if (slot == TEST_SLOT) {
            if (engine != null) {
                engine.trigger(current, player.getWorld());
            }
            return;
        }

        if (slot == COMPONENTS_SLOT) {
            new WorldEventComponentsEditorGUI(player, current, worldEventManager, chatPromptManager,
                    this::onComponentsBack).open();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    /** Repintar no basta: quien vuelve sigue viendo el otro menú. */
    void onComponentsBack() {
        current = worldEventManager.get(current.id()).orElse(current);
        open();
    }

}
