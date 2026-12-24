package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.FishRarity;
import com.sack.rpgroll.fishing.core.Treasure;
import com.sack.rpgroll.fishing.core.TreasureManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

public class TreasureEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "tesoro";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int ICON_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int RARITY_SLOT = 13;
    static final int REWARD_SLOT = 14;
    static final int WEIGHT_SLOT = 15;
    static final int BACK_SLOT = 40;

    private final TreasureManager treasureManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private Treasure current;

    public TreasureEditorGUI(Player player, Treasure treasure, TreasureManager treasureManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.treasure.editor_title",
                "id", treasure.id())), SIZE);
        this.current = treasure;
        this.treasureManager = treasureManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void replace(Treasure updated) {
        current = updated;
        treasureManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        setItem(NAME_SLOT, FishingMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.treasure.field_name", "name", current.displayName())).build()));

        setItem(ICON_SLOT, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(current.icon()))
                .setName(lang.component("gui.treasure.field_icon", "icon", current.icon())).build());

        setItem(DESCRIPTION_SLOT, FishingMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(FishingMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(RARITY_SLOT, FishingMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(lang.component("gui.treasure.field_rarity", "value", current.rarity()))
                .setLore(lang.component("gui.common.click_next")).build()));

        setItem(REWARD_SLOT, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(current.rewardMaterial()),
                current.rewardAmount())
                .setName(lang.component("gui.treasure.field_reward", "amount", current.rewardAmount(), "material",
                        current.rewardMaterial()))
                .setLore(lang.component("gui.treasure.reward_hint")).build());

        setItem(WEIGHT_SLOT, FishingMenus.button(new ItemBuilder(Material.GOLD_NUGGET)
                .setName(lang.component("gui.treasure.field_weight", "value", current.weight()))
                .setLore(lang.component("gui.common.plusminus_1")).build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.treasure.prompt_name"), value ->
                    replace(new Treasure(current.id(), value, current.icon(), current.description(), current.rarity(),
                    current.rewardMaterial(), current.rewardAmount(), current.weight())));
            return;
        }

        if (slot == ICON_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.treasure.prompt_icon"), value -> ChatFormats.read(player,
                    lang, value, ChatFormats::material, icon -> replace(new Treasure(current.id(),
                    current.displayName(), icon, current.description(), current.rarity(), current.rewardMaterial(),
                    current.rewardAmount(), current.weight()))));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.treasure.prompt_description", value ->
                    replace(new Treasure(current.id(), current.displayName(), current.icon(), value, current.rarity(),
                    current.rewardMaterial(), current.rewardAmount(), current.weight())));
            return;
        }

        if (slot == RARITY_SLOT) {
            FishRarity[] values = FishRarity.values();
            FishRarity next = values[(current.rarity().ordinal() + 1) % values.length];
            replace(new Treasure(current.id(), current.displayName(), current.icon(), current.description(), next,
                    current.rewardMaterial(), current.rewardAmount(), current.weight()));
            return;
        }

        if (slot == REWARD_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.treasure.prompt_reward"), value -> ChatFormats.read(player,
                    lang, value,
                    ChatFormats::reward, reward -> replace(new Treasure(current.id(), current.displayName(),
                    current.icon(), current.description(), current.rarity(), reward.getKey(), reward.getValue(),
                    current.weight()))));
            return;
        }

        if (slot == WEIGHT_SLOT) {
            replace(new Treasure(current.id(), current.displayName(), current.icon(), current.description(),
                    current.rarity(), current.rewardMaterial(), current.rewardAmount(),
                    Math.max(0.01, current.weight() + sign)));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
