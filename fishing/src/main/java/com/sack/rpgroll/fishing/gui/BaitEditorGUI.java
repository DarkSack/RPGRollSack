package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.Bait;
import com.sack.rpgroll.fishing.core.BaitManager;
import com.sack.rpgroll.fishing.item.FishingItemFactory;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

public class BaitEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "carnada";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int MATERIAL_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int TAGS_SLOT = 13;
    static final int QUALITY_BONUS_SLOT = 14;
    static final int LEGENDARY_MULT_SLOT = 15;
    static final int GIVE_SLOT = 22;
    static final int BACK_SLOT = 40;

    private final BaitManager baitManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private Bait current;

    public BaitEditorGUI(Player player, Bait bait, BaitManager baitManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.bait.editor_title", "id",
                bait.id())), SIZE);
        this.current = bait;
        this.baitManager = baitManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void replace(Bait updated) {
        current = updated;
        baitManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        setItem(NAME_SLOT, FishingMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.bait.field_name", "name", current.displayName())).build()));

        setItem(MATERIAL_SLOT, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(current.material()))
                .setName(lang.component("gui.bait.field_material", "value", current.material())).build());

        setItem(DESCRIPTION_SLOT, FishingMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(FishingMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(TAGS_SLOT, FishingMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.bait.field_tags", "value", String.join(", ", current.tags())))
                .setLore(lang.component("gui.bait.tags_hint"), lang.component("gui.common.clear_hint")).build()));

        setItem(QUALITY_BONUS_SLOT, FishingMenus.button(new ItemBuilder(Material.GOLD_NUGGET)
                .setName(lang.component("gui.bait.field_quality_bonus", "value", current.qualityBonus()))
                .setLore(lang.component("gui.common.plusminus_05")).build()));

        setItem(LEGENDARY_MULT_SLOT, FishingMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(lang.component("gui.bait.field_legendary_mult", "value",
                        String.format(java.util.Locale.ROOT, "%.1f", current.legendaryWeightMultiplier())))
                .setLore(lang.component("gui.common.plusminus_05")).build()));

        setItem(GIVE_SLOT, FishingMenus.button(new ItemBuilder(Material.CHEST)
                .setName(lang.component("gui.bait.give_button")).build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        double sign = event.getClick() == ClickType.RIGHT ? -0.5 : 0.5;

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.bait.prompt_name"), value -> replace(new Bait(current.id(),
                    value, current.material(), current.description(), current.tags(), current.qualityBonus(),
                    current.legendaryWeightMultiplier())));
            return;
        }

        if (slot == MATERIAL_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.bait.prompt_material"), value -> ChatFormats.read(player,
                    lang, value, ChatFormats::material, material -> replace(new Bait(current.id(),
                    current.displayName(), material, current.description(), current.tags(), current.qualityBonus(),
                    current.legendaryWeightMultiplier()))));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.bait.prompt_description", value ->
                    replace(new Bait(current.id(), current.displayName(), current.material(), value, current.tags(),
                    current.qualityBonus(), current.legendaryWeightMultiplier())));
            return;
        }

        if (slot == TAGS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.bait.prompt_tags",
                    value -> replace(new Bait(current.id(),
                    current.displayName(), current.material(), current.description(), ChatFormats.words(value),
                    current.qualityBonus(), current.legendaryWeightMultiplier())));
            return;
        }

        if (slot == QUALITY_BONUS_SLOT) {
            replace(new Bait(current.id(), current.displayName(), current.material(), current.description(),
                    current.tags(), Math.max(0, current.qualityBonus() + sign), current.legendaryWeightMultiplier()));
            return;
        }

        if (slot == LEGENDARY_MULT_SLOT) {
            replace(new Bait(current.id(), current.displayName(), current.material(), current.description(),
                    current.tags(), current.qualityBonus(), Math.max(0.1, current.legendaryWeightMultiplier() + sign)));
            return;
        }

        if (slot == GIVE_SLOT) {
            player.getInventory().addItem(FishingItemFactory.createBait(current, lang)).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left)); // lo que no cabe
            lang.send(player, "gui.bait.given", "name", current.displayName());
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
