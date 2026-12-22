package com.sack.rpgroll.quests.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.quests.core.Quest;
import com.sack.rpgroll.quests.core.QuestManager;
import com.sack.rpgroll.quests.core.QuestRequirements;
import com.sack.rpgroll.quests.core.QuestRewards;
import com.sack.rpgroll.quests.core.QuestStage;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class QuestBrowserGUI extends InventoryGUI {

    static final String ID = "browser";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final QuestManager questManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<Quest> quests;

    public QuestBrowserGUI(Player player, QuestManager questManager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, QuestsMenus.title(ID, lang.component("browser.title")), SIZE);
        this.questManager = questManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
        this.quests = List.copyOf(questManager.getAll());
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, QuestsMenus.filler());
        }

        for (int i = 0; i < quests.size() && i < CONTENT_SLOTS; i++) {

            Quest quest = quests.get(i);

            // BOOK y no WRITTEN_BOOK: el libro escrito añade "Original" a la descripción.
            setItem(i, new ItemBuilder(Material.BOOK)
                    .setName(ComponentUtils.parseWithDefault(quest.displayName(), NamedTextColor.YELLOW))
                    .setLore(Component.text(quest.id(), NamedTextColor.DARK_GRAY),
                            Component.text(quest.category() + " · " + quest.difficulty(), NamedTextColor.GRAY),
                            lang.component("browser.stage_count", "count", quest.stages().size()),
                            lang.component("browser.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, QuestsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("browser.create_new"))
                .build()));

        setItem(BACK_SLOT, QuestsMenus.button(ItemBuilder.createCancelButton(lang.raw("browser.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < quests.size() && slot < CONTENT_SLOTS) {
            new QuestEditorGUI(player, quests.get(slot), questManager, chatPromptManager, this::reopen, lang).open();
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
        chatPromptManager.promptKey(player, "browser.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (questManager.exists(id)) {
                lang.send(player, "browser.id_exists");
                return;
            }

            Quest quest = new Quest(id, id, null, null, false, 0, QuestRequirements.none(),
                    List.of(new QuestStage("inicio", List.of(), List.of(), null, null)), QuestRewards.none(),
                    null);

            questManager.save(quest);
            refresh();
        });
    }

    private void reopen() {
        refresh();
        open();
    }

    private void refresh() {
        this.quests = List.copyOf(questManager.getAll());
    }

}
