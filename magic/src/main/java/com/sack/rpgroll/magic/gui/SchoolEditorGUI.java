package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.core.MagicSchool;
import com.sack.rpgroll.magic.core.SchoolManager;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Map;

public class SchoolEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "escuela";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int COLOR_SLOT = 11;
    static final int ICON_SLOT = 12;
    static final int DESCRIPTION_SLOT = 13;
    static final int CAST_SOUND_SLOT = 19;
    static final int CAST_EFFECT_SLOT = 20;
    static final int RACE_AFFINITIES_SLOT = 22;
    static final int CLASS_AFFINITIES_SLOT = 23;
    static final int BACK_SLOT = 40;

    private final SchoolManager schoolManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private MagicSchool current;

    public SchoolEditorGUI(Player player, MagicSchool school, SchoolManager schoolManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, MagicMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.school_editor.title", "id",
                school.id())), SIZE);
        this.current = school;
        this.schoolManager = schoolManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void replace(MagicSchool updated) {
        current = updated;
        schoolManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, MagicMenus.filler());
        }

        setItem(NAME_SLOT, MagicMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.common.name_label", "name", current.displayName()))
                .build()));

        setItem(COLOR_SLOT, MagicMenus.button(new ItemBuilder(Material.PAPER)
                .setName(ComponentUtils.parseWithDefault(lang.raw("gui.school_editor.color_label", "color", current.color()),
                        SchoolBrowserGUI.parseColor(current.color())))
                .setLore(lang.component("gui.school_editor.color_lore"))
                .build()));

        setItem(ICON_SLOT, new ItemBuilder(SchoolBrowserGUI.parseMaterial(current.icon()))
                .setName(lang.component("gui.common.icon_label", "icon", current.icon()))
                .build());

        setItem(DESCRIPTION_SLOT, MagicMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(MagicMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(CAST_SOUND_SLOT, MagicMenus.button(new ItemBuilder(Material.NOTE_BLOCK)
                .setName(lang.component("gui.school_editor.cast_sound_label", "value",
                        current.castSoundOnCast() == null ? lang.raw("gui.common.none") : current.castSoundOnCast()))
                .setLore(lang.component("gui.school_editor.cast_sound_lore"))
                .build()));

        setItem(CAST_EFFECT_SLOT, MagicMenus.button(new ItemBuilder(Material.BLAZE_POWDER)
                .setName(lang.component("gui.school_editor.cast_effect_label", "value",
                        current.castEffectId() == null ? lang.raw("gui.common.none") : current.castEffectId()))
                .setLore(lang.component("gui.school_editor.cast_effect_lore"))
                .build()));

        setItem(RACE_AFFINITIES_SLOT, MagicMenus.button(new ItemBuilder(Material.ZOMBIE_HEAD)
                .setName(lang.component("gui.school_editor.race_affinities_label", "count",
                        current.raceAffinities().size()))
                .setLore(affinityLore(current.raceAffinities()))
                .build()));

        setItem(CLASS_AFFINITIES_SLOT, MagicMenus.button(new ItemBuilder(Material.IRON_SWORD)
                .setName(lang.component("gui.school_editor.class_affinities_label", "count",
                        current.classAffinities().size()))
                .setLore(affinityLore(current.classAffinities()))
                .build()));

        setItem(BACK_SLOT, MagicMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    private List<Component> affinityLore(Map<String, Double> affinities) {

        List<Component> lore = new java.util.ArrayList<>();

        for (var entry : affinities.entrySet()) {
            lore.add(lang.component("gui.school_editor.affinity_line", "key", entry.getKey(),
                    "sign", entry.getValue() >= 0 ? "+" : "", "percent", Math.round(entry.getValue() * 100)));
        }

        lore.add(lang.component("gui.school_editor.affinity_lore"));
        lore.add(lang.component("gui.common.clear_hint"));

        return lore;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_name"), value ->
                    replace(new MagicSchool(current.id(), value, current.color(), current.icon(),
                    current.description(), current.castSoundOnCast(), current.castEffectId(), current.raceAffinities(),
                    current.classAffinities())));
            return;
        }

        if (slot == COLOR_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.school_editor.prompt_color"), value ->
                    ChatFormats.read(player, lang, value, ChatFormats::color, color ->
                    replace(new MagicSchool(current.id(), current.displayName(), color, current.icon(),
                    current.description(), current.castSoundOnCast(), current.castEffectId(), current.raceAffinities(),
                    current.classAffinities()))));
            return;
        }

        if (slot == ICON_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_icon"), value -> ChatFormats.read(player,
                    lang, value, ChatFormats::material, icon -> replace(new MagicSchool(current.id(),
                    current.displayName(), current.color(), icon, current.description(), current.castSoundOnCast(),
                    current.castEffectId(), current.raceAffinities(), current.classAffinities()))));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.common.prompt_description", value ->
                    replace(new MagicSchool(current.id(), current.displayName(), current.color(), current.icon(),
                    value, current.castSoundOnCast(), current.castEffectId(), current.raceAffinities(),
                    current.classAffinities())));
            return;
        }

        if (slot == CAST_SOUND_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.school_editor.prompt_cast_sound", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::sound, sound ->
                    replace(new MagicSchool(current.id(), current.displayName(), current.color(), current.icon(),
                    current.description(), sound, current.castEffectId(), current.raceAffinities(),
                    current.classAffinities()))));
            return;
        }

        if (slot == CAST_EFFECT_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.school_editor.prompt_cast_effect", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::orNone, effect ->
                    replace(new MagicSchool(current.id(), current.displayName(), current.color(), current.icon(),
                    current.description(), current.castSoundOnCast(), effect, current.raceAffinities(),
                    current.classAffinities()))));
            return;
        }

        if (slot == RACE_AFFINITIES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.school_editor.prompt_race_affinities", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::fractions, affinities ->
                    replace(new MagicSchool(current.id(), current.displayName(), current.color(), current.icon(),
                    current.description(), current.castSoundOnCast(), current.castEffectId(), affinities,
                    current.classAffinities()))));
            return;
        }

        if (slot == CLASS_AFFINITIES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.school_editor.prompt_class_affinities", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::fractions, affinities ->
                    replace(new MagicSchool(current.id(), current.displayName(), current.color(), current.icon(),
                    current.description(), current.castSoundOnCast(), current.castEffectId(), current.raceAffinities(),
                    affinities))));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
