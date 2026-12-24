package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.FishRarity;
import com.sack.rpgroll.fishing.core.Treasure;
import com.sack.rpgroll.fishing.core.TreasureManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class TreasureBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "tesoros";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final TreasureManager treasureManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private List<Treasure> treasures = List.of();

    public TreasureBrowserGUI(Player player, TreasureManager treasureManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.treasure.browser_title")),
                SIZE);
        this.treasureManager = treasureManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        treasures = List.copyOf(treasureManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        for (int i = 0; i < treasures.size() && i < 36; i++) {

            Treasure treasure = treasures.get(i);

            setItem(i, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(treasure.icon()))
                    .setName(ComponentUtils.parse(treasure.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", treasure.id()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, FishingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.treasure.new_button"))
                .build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < treasures.size() && slot < 36) {
            new TreasureEditorGUI(player, treasures.get(slot), treasureManager, chatPromptManager, this::open)
                    .open();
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
        chatPromptManager.prompt(player, lang.raw("gui.treasure.prompt_new_id"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (treasureManager.exists(id)) {
                        lang.send(player, "gui.treasure.already_exists");
                        return;
                    }

                    treasureManager.save(new Treasure(id, id, "CHEST", "", FishRarity.UNCOMMON, "CHEST", 1, 1.0));
                }));
    }

}
