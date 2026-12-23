package com.sack.rpgroll.ascension.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.core.Affinity;
import com.sack.rpgroll.ascension.core.AffinityManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

public class AffinityEditorGUI extends InventoryGUI {

    static final String ID = "affinity";
    static final int SIZE = 27;
    static final int NAME_SLOT = 10;
    static final int OPPOSING_SLOT = 12;
    static final int RESIST_SLOT = 14;
    static final int BACK_SLOT = 26;

    private final AffinityManager manager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private final LangManager lang;
    private Affinity current;

    public AffinityEditorGUI(Player player, Affinity affinity, AffinityManager manager,
            ChatPromptManager chatPromptManager, Runnable onBack, LangManager lang) {
        super(player, AscensionMenus.title(ID, lang.component("gui.affinity.editor_title", "id",
                Nombres.plano(affinity.displayName(), affinity.id()))), SIZE);
        this.current = affinity;
        this.manager = manager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
        this.lang = lang;
    }

    private void replace(Affinity updated) {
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

        setItem(OPPOSING_SLOT, AscensionMenus.button(new ItemBuilder(Material.SHIELD)
                .setName(lang.component("gui.affinity.opposing_label", "value", current.opposingId() == null
                        ? lang.raw("gui.affinity.opposing_none") : current.opposingId()))
                .setLore(lang.component("gui.affinity.prompt_opposing_hint"),
                        lang.component("gui.common.clear_hint"))
                .build()));

        setItem(RESIST_SLOT, AscensionMenus.button(new ItemBuilder(Material.SHIELD)
                .setName(lang.component("gui.affinity.resist_label", "count", current.resistCauses().size()))
                .setLore(Component.text(String.join(", ", current.resistCauses()), NamedTextColor.GRAY),
                        lang.component("gui.affinity.resist_hint"),
                        lang.component("gui.affinity.resist_example"),
                        lang.component("gui.common.clear_hint"))
                .build()));

        setItem(BACK_SLOT, AscensionMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == NAME_SLOT) {
            chatPromptManager.promptKey(player, "gui.affinity.prompt_new_name", value -> replace(
                    new Affinity(current.id(), value, current.opposingId(), current.resistCauses())));
            return;
        }

        if (slot == OPPOSING_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.affinity.prompt_opposing", value -> {
                String opposing = value.isBlank() || value.trim().equals("-") ? null : value.trim();
                replace(new Affinity(current.id(), current.displayName(), opposing, current.resistCauses()));
            });
            return;
        }

        if (slot == RESIST_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.affinity.prompt_resist",
                    value -> replace(new Affinity(current.id(), current.displayName(), current.opposingId(),
                            ListPrompt.parse(value.toUpperCase(Locale.ROOT)))));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
