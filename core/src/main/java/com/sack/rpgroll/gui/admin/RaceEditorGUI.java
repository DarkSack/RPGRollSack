package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.CoreMenus;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.api.race.Race;
import com.sack.rpgroll.api.race.RacePhysicalModifiers;
import com.sack.rpgroll.race.RaceManagerImpl;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.Material;


/**
 * Editor de una raza — identidad, atributos base y modificadores físicos.
 * "icon" (textura base64 de cabeza) y "passive-traits" se editan como
 * texto libre vía chat, no hay selector visual de skins acá.
 */
public class RaceEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "raza_editor";
    static final int SIZE = 27;
    static final int NAME_SLOT = 9;
    static final int DESCRIPTION_SLOT = 10;
    static final int ATTRIBUTES_SLOT = 11;
    static final int PASSIVE_TRAITS_SLOT = 12;
    static final int LORE_SLOT = 13;
    static final int SCALE_SLOT = 14;
    static final int SPEED_SLOT = 15;
    static final int BACK_SLOT = 26;

    private final RaceManagerImpl raceManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private Race current;

    public RaceEditorGUI(Player player, Race race, RaceManagerImpl raceManager, ChatPromptManager chatPromptManager,
            LangManager lang, Runnable onBack) {
        super(player, CoreMenus.title(BACKGROUND, lang.component("race_editor_gui.title", "id", race.id())), SIZE);
        this.current = race;
        this.raceManager = raceManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
        this.onBack = onBack;
    }

    private void replace(Race updated) {
        current = updated;
        raceManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CoreMenus.filler());
        }

        setItem(NAME_SLOT, CoreMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(ComponentUtils.parse(lang.raw("race_editor_gui.name_slot_name", "name",
                        current.displayName())).colorIfAbsent(NamedTextColor.YELLOW))
                .setLore(lang.component("race_editor_gui.click_new_value"))
                .build()));

        setItem(DESCRIPTION_SLOT, CoreMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("race_editor_gui.description_slot_name"))
                .setLore(CoreMenus.clearable(lang, current.description().isBlank()
                        ? lang.raw("race_editor_gui.no_description")
                        : current.description()))
                .build()));

        setItem(ATTRIBUTES_SLOT, CoreMenus.button(new ItemBuilder(Material.BEACON)
                .setName(lang.component("race_editor_gui.attributes_slot_name", "attributes",
                        current.baseAttributes()))
                .setLore(lang.component("race_editor_gui.attributes_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(PASSIVE_TRAITS_SLOT, CoreMenus.button(new ItemBuilder(Material.BOOK)
                .setName(lang.component("race_editor_gui.passive_traits_slot_name", "traits",
                        String.join(", ", current.passiveTraits())))
                .setLore(lang.component("race_editor_gui.passive_traits_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(LORE_SLOT, CoreMenus.button(new ItemBuilder(Material.PAPER)
                .setName(lang.component("race_editor_gui.lore_slot_name", "count", current.lore().size()))
                .setLore(lang.component("race_editor_gui.lore_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(SCALE_SLOT, CoreMenus.button(new ItemBuilder(Material.ARMOR_STAND)
                .setName(lang.component("race_editor_gui.scale_slot_name", "scale",
                        current.physicalModifiers().scale()))
                .setLore(lang.component("race_editor_gui.scale_slot_lore"))
                .build()));

        setItem(SPEED_SLOT, CoreMenus.button(new ItemBuilder(Material.FEATHER)
                .setName(lang.component("race_editor_gui.speed_slot_name", "percent",
                        Math.round(current.physicalModifiers().movementSpeedPercent() * 100)))
                .setLore(lang.component("race_editor_gui.speed_slot_lore"))
                .build()));

        setItem(BACK_SLOT, CoreMenus.button(ItemBuilder.createCancelButton(lang.raw("race_editor_gui.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        ClickType click = event.getClick();

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("race_editor_gui.prompt_name"), value -> replace(new Race(current.id(),
                    value, current.description(), current.baseAttributes(), current.passiveTraits(), current.icon(),
                    current.lore(), current.physicalModifiers())));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "race_editor_gui.prompt_description",
                    value -> replace(new Race(current.id(),
                    current.displayName(), value, current.baseAttributes(), current.passiveTraits(), current.icon(),
                    current.lore(), current.physicalModifiers())));
            return;
        }

        if (slot == ATTRIBUTES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "race_editor_gui.prompt_attributes", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::attributes, attributes ->
                    replace(new Race(current.id(), current.displayName(), current.description(), attributes,
                    current.passiveTraits(), current.icon(), current.lore(), current.physicalModifiers()))));
            return;
        }

        if (slot == PASSIVE_TRAITS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "race_editor_gui.prompt_passive_traits", value ->
                    ChatFormats.read(player, lang, value, line -> ChatFormats.list(line, ","), traits ->
                    replace(new Race(current.id(), current.displayName(), current.description(),
                    current.baseAttributes(), traits, current.icon(), current.lore(), current.physicalModifiers()))));
            return;
        }

        if (slot == LORE_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "race_editor_gui.prompt_lore", value ->
                    ChatFormats.read(player, lang, value, line -> ChatFormats.list(line, ";"), lore ->
                    replace(new Race(current.id(), current.displayName(), current.description(),
                    current.baseAttributes(), current.passiveTraits(), current.icon(), lore,
                    current.physicalModifiers()))));
            return;
        }

        if (slot == SCALE_SLOT) {
            double delta = click == ClickType.RIGHT ? -0.1 : 0.1;
            var physical = current.physicalModifiers();
            RacePhysicalModifiers updated = new RacePhysicalModifiers(
                    ChatFormats.step(physical.scale(), delta, 0.1),
                    physical.movementSpeedPercent(), physical.extraHealth(), physical.knockbackResistance());
            replace(new Race(current.id(), current.displayName(), current.description(), current.baseAttributes(),
                    current.passiveTraits(), current.icon(), current.lore(), updated));
            return;
        }

        if (slot == SPEED_SLOT) {
            double delta = click == ClickType.RIGHT ? -0.05 : 0.05;
            var physical = current.physicalModifiers();
            RacePhysicalModifiers updated = new RacePhysicalModifiers(physical.scale(),
                    ChatFormats.step(physical.movementSpeedPercent(), delta, -0.95), physical.extraHealth(),
                    physical.knockbackResistance());
            replace(new Race(current.id(), current.displayName(), current.description(), current.baseAttributes(),
                    current.passiveTraits(), current.icon(), current.lore(), updated));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
