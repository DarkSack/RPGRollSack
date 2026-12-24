package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.Junk;
import com.sack.rpgroll.fishing.core.JunkManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class JunkBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "basuras";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final JunkManager junkManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private List<Junk> junks = List.of();

    public JunkBrowserGUI(Player player, JunkManager junkManager, ChatPromptManager chatPromptManager, Runnable onBack)
            {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.junk.browser_title")),
                SIZE);
        this.junkManager = junkManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        junks = List.copyOf(junkManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        for (int i = 0; i < junks.size() && i < 36; i++) {

            Junk junk = junks.get(i);

            setItem(i, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(junk.icon()))
                    .setName(ComponentUtils.parse(junk.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", junk.id()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, FishingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.junk.new_button"))
                .build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < junks.size() && slot < 36) {
            new JunkEditorGUI(player, junks.get(slot), junkManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("gui.junk.prompt_new_id"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (junkManager.exists(id)) {
                        lang.send(player, "gui.junk.already_exists");
                        return;
                    }

                    junkManager.save(new Junk(id, id, "LEATHER_BOOTS", "", 1.0));
                }));
    }

}
