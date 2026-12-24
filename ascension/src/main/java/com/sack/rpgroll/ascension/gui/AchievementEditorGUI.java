package com.sack.rpgroll.ascension.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.deferred.Achievement;
import com.sack.rpgroll.ascension.deferred.AchievementManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class AchievementEditorGUI extends InventoryGUI {

    static final String ID = "achievement";
    static final int SIZE = 27;
    static final int NAME_SLOT = 10;
    static final int DESCRIPTION_SLOT = 16;
    static final int BACK_SLOT = 26;

    private final AchievementManager manager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private final LangManager lang;
    private Achievement current;

    public AchievementEditorGUI(Player player, Achievement achievement, AchievementManager manager,
            ChatPromptManager chatPromptManager, Runnable onBack, LangManager lang) {
        super(player, AscensionMenus.title(ID, lang.component("gui.achievement.editor_title", "id",
                Nombres.plano(achievement.displayName(), achievement.id()))), SIZE);
        this.current = achievement;
        this.manager = manager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
        this.lang = lang;
    }

    private void replace(Achievement updated) {
        current = updated;
        manager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, AscensionMenus.filler());
        }

        setItem(NAME_SLOT, AscensionMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.common.name_label", "name", current.displayName()))
                .setLore(lang.component("gui.common.click_new_value"))
                .build()));

        List<Component> description = new ArrayList<>(ItemBuilder.toLoreLines(current.description().isBlank()
                ? lang.raw("gui.achievement.description_empty") : current.description()));
        description.add(lang.component("gui.common.clear_hint"));

        setItem(DESCRIPTION_SLOT, AscensionMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.achievement.description_label"))
                .setLore(description)
                .build()));

        setItem(BACK_SLOT, AscensionMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == NAME_SLOT) {
            chatPromptManager.promptKey(player, "gui.achievement.prompt_new_name",
                    value -> replace(current.withDisplayName(value)));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.achievement.prompt_description",
                    value -> replace(current.withDescription(value)));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
