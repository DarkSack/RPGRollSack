package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.Bait;
import com.sack.rpgroll.fishing.core.BaitManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Set;

public class BaitBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "carnadas";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final BaitManager baitManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private List<Bait> baits = List.of();

    public BaitBrowserGUI(Player player, BaitManager baitManager, ChatPromptManager chatPromptManager, Runnable onBack)
            {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.bait.browser_title")),
                SIZE);
        this.baitManager = baitManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        baits = List.copyOf(baitManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        for (int i = 0; i < baits.size() && i < 36; i++) {

            Bait bait = baits.get(i);

            setItem(i, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(bait.material()))
                    .setName(ComponentUtils.parse(bait.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", bait.id()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, FishingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.bait.new_button"))
                .build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < baits.size() && slot < 36) {
            new BaitEditorGUI(player, baits.get(slot), baitManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("gui.bait.prompt_new_id"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (baitManager.exists(id)) {
                        lang.send(player, "gui.bait.already_exists");
                        return;
                    }

                    baitManager.save(new Bait(id, id, "STRING", "", Set.of(), 0, 1.0));
                }));
    }

}
