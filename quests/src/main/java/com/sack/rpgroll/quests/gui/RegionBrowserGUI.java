package com.sack.rpgroll.quests.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.quests.region.Region;
import com.sack.rpgroll.quests.region.RegionManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class RegionBrowserGUI extends InventoryGUI {

    static final String ID = "regions";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final RegionManager regionManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<Region> regions;

    public RegionBrowserGUI(Player player, RegionManager regionManager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, QuestsMenus.title(ID, lang.component("region_browser.title")), SIZE);
        this.regionManager = regionManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
        this.regions = List.copyOf(regionManager.getAll());
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, QuestsMenus.filler());
        }

        for (int i = 0; i < regions.size() && i < CONTENT_SLOTS; i++) {

            Region region = regions.get(i);

            setItem(i, new ItemBuilder(Material.MAP)
                    .setName(Component.text(region.id(), NamedTextColor.YELLOW))
                    .setLore(lang.component("region_browser.world_label", "world", region.world()),
                            lang.component("region_browser.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, QuestsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("region_browser.create_new"))
                .build()));

        setItem(BACK_SLOT, QuestsMenus.button(ItemBuilder.createCancelButton(lang.raw("region_browser.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < regions.size() && slot < CONTENT_SLOTS) {
            new RegionEditorGUI(player, regions.get(slot), regionManager, this::reopen, lang).open();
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
        chatPromptManager.promptKey(player, "region_browser.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (regionManager.exists(id)) {
                lang.send(player, "region_browser.id_exists");
                return;
            }

            Location loc = player.getLocation();
            Region region = new Region(id, loc.getWorld().getName(), loc.getX() - 5, loc.getY() - 5, loc.getZ() - 5,
                    loc.getX() + 5, loc.getY() + 5, loc.getZ() + 5);

            regionManager.save(region);
            refresh();
        });
    }

    private void reopen() {
        refresh();
        open();
    }

    private void refresh() {
        this.regions = List.copyOf(regionManager.getAll());
    }

}
