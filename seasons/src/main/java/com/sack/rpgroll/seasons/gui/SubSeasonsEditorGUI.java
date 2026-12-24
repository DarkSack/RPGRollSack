package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.Season;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.SubSeason;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class SubSeasonsEditorGUI extends InventoryGUI {

    static final String ID = "subseasons";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int ADD_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final SeasonManager seasonManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Season current;

    public SubSeasonsEditorGUI(Player player, Season season, SeasonManager seasonManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.sub_seasons_editor.title",
                        "id", ChatFormats.plain(season.displayName()))), SIZE);
        this.current = season;
        this.seasonManager = seasonManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(List<SubSeason> subSeasons) {
        current = new Season(current.id(), current.displayName(), current.icon(), current.color(),
                current.description(), current.durationAmount(), current.durationUnit(), current.climate(),
                subSeasons, current.biomeTemperatureModifiers(), current.vegetationEffects(),
                current.mobModifiers(), current.exclusiveBossId(), current.worldEventIds(),
                current.worldEventDailyChance(), current.tags());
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

        List<SubSeason> subSeasons = current.subSeasons();

        for (int i = 0; i < subSeasons.size() && i < LIST_SLOTS; i++) {

            SubSeason sub = subSeasons.get(i);

            List<Component> lore = new ArrayList<>();
            lore.add(lang.component("gui.common.id_label", "id", sub.id()));
            lore.add(lang.component("gui.sub_seasons_editor.duration_label", "amount", sub.durationAmount(), "unit",
                    sub.durationUnit()));
            if (sub.temperatureOverride() != null) {
                lore.add(lang.component("gui.sub_seasons_editor.temperature_label", "temperature",
                        sub.temperatureOverride()));
            }
            lore.add(lang.component("gui.common.shift_remove"));

            setItem(i, new ItemBuilder(Material.BOOK)
                    .setName(ComponentUtils.parseWithDefault((i + 1) + ". " + sub.displayName(), NamedTextColor.GREEN))
                    .setLore(lore)
                    .build());
        }

        setItem(ADD_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.sub_seasons_editor.add"))
                .setLore(lang.component("gui.sub_seasons_editor.add_lore_1"),
                        lang.component("gui.sub_seasons_editor.add_lore_2"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < current.subSeasons().size() && slot < LIST_SLOTS) {
            if (event.isShiftClick()) {
                List<SubSeason> subSeasons = new ArrayList<>(current.subSeasons());
                subSeasons.remove(slot);
                replace(subSeasons);
            }
            return;
        }

        if (slot == ADD_SLOT) {
            LangManager lang = chatPromptManager.lang();
            chatPromptManager.prompt(player, lang.raw("gui.sub_seasons_editor.prompt_add"),
                    value -> ChatFormats.read(player, lang, value, ChatFormats::subSeason, added -> {
                        List<SubSeason> subSeasons = new ArrayList<>(current.subSeasons());
                        subSeasons.add(added);
                        replace(subSeasons);
                    }));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }
}
