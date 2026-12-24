package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.core.Grimoire;
import com.sack.rpgroll.magic.core.GrimoireManager;
import com.sack.rpgroll.magic.core.SpellManager;
import com.sack.rpgroll.magic.item.MagicItemFactory;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class GrimoireEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "grimorio";
    static final int SIZE = 54;

    static final int NAME_SLOT = 10;
    static final int ICON_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int SCHOOL_SLOT = 13;
    static final int LEVEL_SLOT = 14;

    static final int SPELLS_START = 18;
    static final int SPELLS_MAX = 27;
    static final int GIVE_SLOT = 48;
    static final int ADD_SPELL_SLOT = 49;
    static final int BACK_SLOT = 53;

    private final GrimoireManager grimoireManager;
    private final SpellManager spellManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private Grimoire current;

    public GrimoireEditorGUI(Player player, Grimoire grimoire, GrimoireManager grimoireManager,
            SpellManager spellManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, MagicMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.grimoire_editor.title",
                "id", grimoire.id())), SIZE);
        this.current = grimoire;
        this.grimoireManager = grimoireManager;
        this.spellManager = spellManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void replace(Grimoire updated) {
        current = updated;
        grimoireManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, MagicMenus.filler());
        }

        setItem(NAME_SLOT, MagicMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.common.name_label", "name", current.displayName())).build()));

        setItem(ICON_SLOT, new ItemBuilder(SchoolBrowserGUI.parseMaterial(current.icon()))
                .setName(lang.component("gui.common.icon_label", "icon", current.icon())).build());

        setItem(DESCRIPTION_SLOT, MagicMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(MagicMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(SCHOOL_SLOT, MagicMenus.button(new ItemBuilder(Material.ENCHANTED_BOOK)
                .setName(lang.component("gui.grimoire_editor.school_label", "value",
                        current.schoolId() == null ? lang.raw("gui.grimoire_editor.school_any") : current.schoolId()))
                .setLore(lang.component("gui.grimoire_editor.school_lore"), lang.component("gui.common.clear_hint"))
                .build()));

        setItem(LEVEL_SLOT, MagicMenus.button(new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                .setName(lang.component("gui.grimoire_editor.level_label", "level", current.requiredLevel()))
                .setLore(lang.component("gui.common.step_1")).build()));

        List<String> spellIds = current.spellIds();

        for (int i = 0; i < spellIds.size() && i < SPELLS_MAX; i++) {

            String spellId = spellIds.get(i);
            String displayName = spellManager.get(spellId).map(spell -> spell.displayName()).orElse(spellId);

            setItem(SPELLS_START + i, new ItemBuilder(Material.BLAZE_POWDER)
                    .setName(ComponentUtils.parseWithDefault(displayName, NamedTextColor.LIGHT_PURPLE))
                    .setLore(lang.component("gui.common.id_label", "id", spellId),
                            lang.component("gui.common.shift_remove"))
                    .build());
        }

        setItem(GIVE_SLOT, MagicMenus.button(new ItemBuilder(Material.CHEST)
                .setName(lang.component("gui.grimoire_editor.give"))
                .build()));

        setItem(ADD_SPELL_SLOT, MagicMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.grimoire_editor.add_spell"))
                .setLore(lang.component("gui.grimoire_editor.add_spell_lore")).build()));

        setItem(BACK_SLOT, MagicMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        ClickType click = event.getClick();
        int sign = click == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_name"), value ->
                    replace(new Grimoire(current.id(), value, current.icon(), current.description(),
                    current.schoolId(), current.requiredLevel(), current.spellIds())));
            return;
        }

        if (slot == ICON_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_icon"), value -> ChatFormats.read(player,
                    lang, value, ChatFormats::material, icon -> replace(new Grimoire(current.id(),
                    current.displayName(), icon, current.description(), current.schoolId(), current.requiredLevel(),
                    current.spellIds()))));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.common.prompt_description", value ->
                    replace(new Grimoire(current.id(), current.displayName(), current.icon(), value,
                    current.schoolId(), current.requiredLevel(), current.spellIds())));
            return;
        }

        if (slot == SCHOOL_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.grimoire_editor.prompt_school", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::orNone, school ->
                    replace(new Grimoire(current.id(), current.displayName(), current.icon(), current.description(),
                    school, current.requiredLevel(), current.spellIds()))));
            return;
        }

        if (slot == LEVEL_SLOT) {
            replace(new Grimoire(current.id(), current.displayName(), current.icon(), current.description(),
                    current.schoolId(), Math.max(0, current.requiredLevel() + sign), current.spellIds()));
            return;
        }

        if (slot >= SPELLS_START && slot < SPELLS_START + Math.min(current.spellIds().size(), SPELLS_MAX)) {
            if (event.isShiftClick()) {
                List<String> spellIds = new ArrayList<>(current.spellIds());
                spellIds.remove(slot - SPELLS_START);
                replace(new Grimoire(current.id(), current.displayName(), current.icon(), current.description(),
                        current.schoolId(), current.requiredLevel(), spellIds));
            }
            return;
        }

        if (slot == GIVE_SLOT) {
            player.getInventory().addItem(MagicItemFactory.createGrimoire(current, lang)).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left)); // lo que no cabe
            lang.send(player, "gui.grimoire_editor.given", "name", current.displayName());
            return;
        }

        if (slot == ADD_SPELL_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.grimoire_editor.prompt_add_spell"), value -> {

                String spellId = value.trim().toLowerCase(java.util.Locale.ROOT);

                if (!spellManager.exists(spellId)) {
                    lang.send(player, "gui.grimoire_editor.unknown_spell");
                    return;
                }

                if (current.spellIds().contains(spellId)) {
                    lang.send(player, "gui.grimoire_editor.spell_already_added");
                    return;
                }

                List<String> spellIds = new ArrayList<>(current.spellIds());
                spellIds.add(spellId);
                replace(new Grimoire(current.id(), current.displayName(), current.icon(), current.description(),
                        current.schoolId(), current.requiredLevel(), spellIds));
            });
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
