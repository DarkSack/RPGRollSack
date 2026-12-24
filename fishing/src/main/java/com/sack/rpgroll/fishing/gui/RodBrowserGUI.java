package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.FishingRod;
import com.sack.rpgroll.fishing.core.FishingRodManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Set;

public class RodBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "canas";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final FishingRodManager rodManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private List<FishingRod> rods = List.of();

    public RodBrowserGUI(Player player, FishingRodManager rodManager, ChatPromptManager chatPromptManager, Runnable
            onBack) {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.rod.browser_title")),
                SIZE);
        this.rodManager = rodManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        rods = List.copyOf(rodManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        for (int i = 0; i < rods.size() && i < 36; i++) {

            FishingRod rod = rods.get(i);

            setItem(i, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(rod.material()))
                    .setName(ComponentUtils.parse(rod.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", rod.id()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, FishingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.rod.new_button"))
                .build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < rods.size() && slot < 36) {
            new RodEditorGUI(player, rods.get(slot), rodManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("gui.rod.prompt_new_id"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (rodManager.exists(id)) {
                        lang.send(player, "gui.rod.already_exists");
                        return;
                    }

                    rodManager.save(new FishingRod(id, id, "FISHING_ROD", "", 64, 1.0, 1.0, 0, 1.0, 1.0, Set.of()));
                }));
    }

}
