package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.Season;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.SeasonMobModifier;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class MobModifiersEditorGUI extends InventoryGUI {

    static final String ID = "mobs";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int ADD_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final SeasonManager seasonManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Season current;

    public MobModifiersEditorGUI(Player player, Season season, SeasonManager seasonManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.mob_modifiers_editor.title",
                        "id", ChatFormats.plain(season.displayName()))), SIZE);
        this.current = season;
        this.seasonManager = seasonManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(List<SeasonMobModifier> modifiers) {
        current = new Season(current.id(), current.displayName(), current.icon(), current.color(),
                current.description(), current.durationAmount(), current.durationUnit(), current.climate(),
                current.subSeasons(), current.biomeTemperatureModifiers(), current.vegetationEffects(), modifiers,
                current.exclusiveBossId(), current.worldEventIds(), current.worldEventDailyChance(),
                current.tags());
        seasonManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        List<SeasonMobModifier> modifiers = current.mobModifiers();

        for (int i = 0; i < modifiers.size() && i < LIST_SLOTS; i++) {

            SeasonMobModifier modifier = modifiers.get(i);

            setItem(i, new ItemBuilder(Material.ZOMBIE_HEAD)
                    .setName(Component.text(modifier.mobId(), NamedTextColor.GREEN))
                    .setLore(lang.component("gui.mob_modifiers_editor.chance_label", "percent",
                            Math.round(modifier.extraSpawnChance() * 100)),
                            lang.component("gui.common.shift_remove"))
                    .build());
        }

        setItem(ADD_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.mob_modifiers_editor.add"))
                .setLore(lang.component("gui.mob_modifiers_editor.add_lore"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < current.mobModifiers().size() && slot < LIST_SLOTS) {
            if (event.isShiftClick()) {
                List<SeasonMobModifier> modifiers = new ArrayList<>(current.mobModifiers());
                modifiers.remove(slot);
                replace(modifiers);
            }
            return;
        }

        if (slot == ADD_SLOT) {
            LangManager lang = chatPromptManager.lang();
            chatPromptManager.prompt(player, lang.raw("gui.mob_modifiers_editor.prompt_add"),
                    value -> ChatFormats.read(player, lang, value, ChatFormats::mobModifier, added -> {
                        List<SeasonMobModifier> modifiers = new ArrayList<>(current.mobModifiers());
                        modifiers.add(added);
                        replace(modifiers);
                    }));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
