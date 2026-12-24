package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.core.Rune;
import com.sack.rpgroll.magic.core.RuneManager;
import com.sack.rpgroll.magic.core.RuneModifierType;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Map;

public class RuneBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "runas";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final RuneManager runeManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<Rune> runes = List.of();

    public RuneBrowserGUI(Player player, RuneManager runeManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, MagicMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.rune_browser.title")), SIZE);
        this.runeManager = runeManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        runes = List.copyOf(runeManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, MagicMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < runes.size() && i < 36; i++) {

            Rune rune = runes.get(i);

            setItem(i, new ItemBuilder(SchoolBrowserGUI.parseMaterial(rune.icon()))
                    .setName(ComponentUtils.parse(rune.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", rune.id()),
                            lang.component("gui.rune_browser.type_label", "type", rune.type()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, MagicMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.rune_browser.new"))
                .build()));

        setItem(BACK_SLOT, MagicMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < runes.size() && slot < 36) {
            new RuneEditorGUI(player, runes.get(slot), runeManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.rune_browser.prompt_new_id"), value ->
                ChatFormats.read(player, chatPromptManager.lang(), value, ChatFormats::id, id -> {
                    if (runeManager.exists(id)) {
                        chatPromptManager.lang().send(player, "gui.rune_browser.already_exists");
                        return;
                    }

                    Rune rune = new Rune(id, id, "EMERALD", "", RuneModifierType.PIERCING, Map.of("max-pierces", "3"));
                    runeManager.save(rune);
                }));
    }

}
