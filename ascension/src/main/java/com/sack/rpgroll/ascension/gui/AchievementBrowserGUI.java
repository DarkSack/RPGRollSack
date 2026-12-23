package com.sack.rpgroll.ascension.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.deferred.Achievement;
import com.sack.rpgroll.ascension.deferred.AchievementManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class AchievementBrowserGUI extends InventoryGUI {

    static final String ID = "achievements";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final AchievementManager manager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<Achievement> achievements = List.of();

    public AchievementBrowserGUI(Player player, AchievementManager manager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, AscensionMenus.title(ID, lang.component("gui.achievement.browser_title")), SIZE);
        this.manager = manager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
    }

    @Override
    public void build() {

        achievements = List.copyOf(manager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, AscensionMenus.filler());
        }

        for (int i = 0; i < achievements.size() && i < LIST_SLOTS; i++) {
            Achievement achievement = achievements.get(i);
            setItem(i, new ItemBuilder(Material.GOLDEN_APPLE)
                    .setName(Nombres.titulo(achievement.displayName(), achievement.id()))
                    .setLore(Nombres.id(achievement.id()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, AscensionMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.achievement.create_new"))
                .build()));

        setItem(BACK_SLOT, AscensionMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < achievements.size() && slot < LIST_SLOTS) {
            new AchievementEditorGUI(player, achievements.get(slot), manager, chatPromptManager, this::open, lang)
                    .open();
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
        chatPromptManager.promptKey(player, "gui.achievement.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (manager.exists(id)) {
                lang.send(player, "gui.achievement.id_exists");
                return;
            }

            manager.save(new Achievement(id, id, ""));
        });
    }
}
