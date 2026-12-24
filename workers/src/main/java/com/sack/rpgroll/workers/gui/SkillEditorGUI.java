package com.sack.rpgroll.workers.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.workers.core.skill.Skill;
import com.sack.rpgroll.workers.core.skill.SkillManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

public class SkillEditorGUI extends InventoryGUI {

    /** El fondo, en tools/workers/menus.py. */
    static final String BACKGROUND = "habilidad";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int PROFESSION_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int ATTRIBUTE_KEY_SLOT = 13;
    static final int MAX_LEVEL_SLOT = 14;
    static final int VALUE_PER_LEVEL_SLOT = 15;
    static final int BACK_SLOT = 40;

    private final SkillManager skillManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Skill current;

    public SkillEditorGUI(Player player, Skill skill, SkillManager skillManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, WorkerMenus.title(BACKGROUND, ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.title", "id", skill.id()), NamedTextColor.GOLD)), SIZE);
        this.current = skill;
        this.skillManager = skillManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(Skill updated) {
        current = updated;
        skillManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, WorkerMenus.filler());
        }

        setItem(NAME_SLOT, WorkerMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(chatPromptManager.lang().component("gui.skill.editor.name", "name", current.displayName())).build()));

        setItem(PROFESSION_SLOT, WorkerMenus.button(new ItemBuilder(Material.VILLAGER_SPAWN_EGG)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.profession", "profession",
                        current.professionId()), NamedTextColor.AQUA)).build()));

        setItem(DESCRIPTION_SLOT, WorkerMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.profession.editor.description"), NamedTextColor.YELLOW))
                .setLore(ItemBuilder.toLoreLines((current.description().isBlank()
                        ? chatPromptManager.lang().raw("gui.editor.no_description") : current.description())
                        + "\n" + chatPromptManager.lang().raw("gui.common.clear_hint")))
                .build()));

        setItem(ATTRIBUTE_KEY_SLOT, WorkerMenus.button(new ItemBuilder(Material.COMPASS)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.attribute_key", "key",
                        current.attributeKey()), NamedTextColor.GOLD)).build()));

        setItem(MAX_LEVEL_SLOT, WorkerMenus.button(new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.max_level", "level",
                        current.maxLevel()), NamedTextColor.GREEN))
                .setLore(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.max_level_hint"), NamedTextColor.GRAY))
                .build()));

        setItem(VALUE_PER_LEVEL_SLOT, WorkerMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.value_per_level", "value",
                        current.valuePerLevel()), NamedTextColor.LIGHT_PURPLE))
                .setLore(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.skill.editor.value_per_level_hint"), NamedTextColor.GRAY)).build()));

        setItem(BACK_SLOT, WorkerMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int intSign = event.getClick() == ClickType.RIGHT ? -1 : 1;
        double doubleSign = event.getClick() == ClickType.RIGHT ? -0.5 : 0.5;

        if (slot == NAME_SLOT) {
            ask("gui.editor.prompt_name", ChatFormats::text, value -> replace(new Skill(current.id(), value,
                    current.description(), current.professionId(), current.maxLevel(), current.attributeKey(),
                    current.valuePerLevel())));
        } else if (slot == PROFESSION_SLOT) {
            ask("gui.skill.editor.prompt_profession", ChatFormats::text,
                    value -> replace(new Skill(current.id(),
                    current.displayName(), current.description(), value.trim().toLowerCase(Locale.ROOT), current.maxLevel(),
                    current.attributeKey(), current.valuePerLevel())));
        } else if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_description", value -> replace(new Skill(current.id(),
                    current.displayName(), value, current.professionId(), current.maxLevel(), current.attributeKey(),
                    current.valuePerLevel())));
        } else if (slot == ATTRIBUTE_KEY_SLOT) {
            ask("gui.skill.editor.prompt_attribute_key", ChatFormats::text,
                    value -> replace(new Skill(current.id(),
                    current.displayName(), current.description(), current.professionId(), current.maxLevel(), value,
                    current.valuePerLevel())));
        } else if (slot == MAX_LEVEL_SLOT) {
            replace(new Skill(current.id(), current.displayName(), current.description(), current.professionId(),
                    Math.max(1, current.maxLevel() + intSign * 5), current.attributeKey(), current.valuePerLevel()));
        } else if (slot == VALUE_PER_LEVEL_SLOT) {
            replace(new Skill(current.id(), current.displayName(), current.description(), current.professionId(),
                    current.maxLevel(), current.attributeKey(), ChatFormats.step(current.valuePerLevel(), doubleSign, 0)));
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private <T> void ask(String questionKey, Function<String, T> parser, Consumer<T> action) {
        chatPromptManager.prompt(player, chatPromptManager.lang().raw(questionKey),
                value -> ChatFormats.read(player, chatPromptManager.lang(), value, parser, action));
    }

}
