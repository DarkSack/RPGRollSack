package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.CalendarManager;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.SeasonRegion;
import com.sack.rpgroll.seasons.core.SeasonRegionManager;
import com.sack.rpgroll.seasons.core.SeasonRegionOverrideMode;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class SeasonRegionBrowserGUI extends InventoryGUI {

    static final String ID = "regions";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final SeasonRegionManager regionManager;
    private final SeasonManager seasonManager;
    private final CalendarManager calendarManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<SeasonRegion> regions = List.of();

    public SeasonRegionBrowserGUI(Player player, SeasonRegionManager regionManager, SeasonManager seasonManager,
            CalendarManager calendarManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID, chatPromptManager.lang().component("gui.region_browser.title")), SIZE);
        this.regionManager = regionManager;
        this.seasonManager = seasonManager;
        this.calendarManager = calendarManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        regions = List.copyOf(regionManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < regions.size() && i < LIST_SLOTS; i++) {

            SeasonRegion region = regions.get(i);

            setItem(i, new ItemBuilder(Material.MAP)
                    .setName(Component.text(region.id(), NamedTextColor.GOLD))
                    .setLore(lang.component("gui.common.world_label", "world", region.world()),
                            lang.component("gui.common.mode_label", "mode", region.overrideMode()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.region_browser.new"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < regions.size() && slot < LIST_SLOTS) {
            new SeasonRegionEditorGUI(player, regions.get(slot), regionManager, seasonManager, calendarManager,
                    chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("gui.region_browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (regionManager.exists(id)) {
            chatPromptManager.lang().send(player, "gui.region_browser.already_exists");
            return;
        }

        var loc = player.getLocation();

        SeasonRegion region = new SeasonRegion(id, loc.getWorld().getName(),
                loc.getBlockX() - 10, 0, loc.getBlockZ() - 10,
                loc.getBlockX() + 10, 255, loc.getBlockZ() + 10,
                SeasonRegionOverrideMode.FOLLOW_WORLD_CALENDAR, null, null);

        regionManager.save(region);
    }

}
