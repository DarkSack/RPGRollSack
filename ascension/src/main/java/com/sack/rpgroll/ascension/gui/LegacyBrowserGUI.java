package com.sack.rpgroll.ascension.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.deferred.LegacyTier;
import com.sack.rpgroll.ascension.deferred.LegacyManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class LegacyBrowserGUI extends InventoryGUI {

    static final String ID = "legacies";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final LegacyManager manager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<LegacyTier> tiers = List.of();

    public LegacyBrowserGUI(Player player, LegacyManager manager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, AscensionMenus.title(ID, lang.component("gui.legacy.browser_title")), SIZE);
        this.manager = manager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
    }

    @Override
    public void build() {

        tiers = List.copyOf(manager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, AscensionMenus.filler());
        }

        for (int i = 0; i < tiers.size() && i < LIST_SLOTS; i++) {
            LegacyTier tier = tiers.get(i);
            setItem(i, new ItemBuilder(Material.NETHER_STAR)
                    .setName(Component.text(tier.id(), NamedTextColor.YELLOW))
                    .setLore(lang.component("gui.legacy.item_prestige", "prestige", tier.requiredPrestige()),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, AscensionMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.legacy.create_new"))
                .build()));

        setItem(BACK_SLOT, AscensionMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < tiers.size() && slot < LIST_SLOTS) {
            new LegacyEditorGUI(player, tiers.get(slot), manager, this::open, lang).open();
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
        chatPromptManager.promptKey(player, "gui.legacy.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (manager.exists(id)) {
                lang.send(player, "gui.legacy.id_exists");
                return;
            }

            manager.save(new LegacyTier(id, 1, 5, 0));
        });
    }
}
