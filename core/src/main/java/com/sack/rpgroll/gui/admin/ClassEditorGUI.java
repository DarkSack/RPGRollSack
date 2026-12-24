package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.CoreMenus;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.api.playerclass.PlayerClass;
import com.sack.rpgroll.playerclass.ClassManagerImpl;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;


public class ClassEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "clase_editor";
    static final int SIZE = 27;
    static final int NAME_SLOT = 9;
    static final int DESCRIPTION_SLOT = 10;
    static final int ATTRIBUTES_SLOT = 11;
    static final int PASSIVE_TRAITS_SLOT = 12;
    static final int LORE_SLOT = 13;
    static final int BACK_SLOT = 26;

    private final ClassManagerImpl classManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private PlayerClass current;

    public ClassEditorGUI(Player player, PlayerClass playerClass, ClassManagerImpl classManager,
            ChatPromptManager chatPromptManager, LangManager lang, Runnable onBack) {
        super(player, CoreMenus.title(BACKGROUND, lang.component("class_editor_gui.title", "id", playerClass.id())),
                SIZE);
        this.current = playerClass;
        this.classManager = classManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
        this.onBack = onBack;
    }

    private void replace(PlayerClass updated) {
        current = updated;
        classManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CoreMenus.filler());
        }

        setItem(NAME_SLOT, CoreMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(ComponentUtils.parse(lang.raw("class_editor_gui.name_slot_name", "name",
                        current.displayName())).colorIfAbsent(NamedTextColor.YELLOW))
                .setLore(lang.component("class_editor_gui.click_new_value"))
                .build()));

        setItem(DESCRIPTION_SLOT, CoreMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("class_editor_gui.description_slot_name"))
                .setLore(CoreMenus.clearable(lang, current.description().isBlank()
                        ? lang.raw("class_editor_gui.no_description")
                        : current.description()))
                .build()));

        setItem(ATTRIBUTES_SLOT, CoreMenus.button(new ItemBuilder(Material.BEACON)
                .setName(lang.component("class_editor_gui.attributes_slot_name", "attributes",
                        current.baseAttributes()))
                .setLore(lang.component("class_editor_gui.attributes_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(PASSIVE_TRAITS_SLOT, CoreMenus.button(new ItemBuilder(Material.BOOK)
                .setName(lang.component("class_editor_gui.passive_traits_slot_name", "traits",
                        String.join(", ", current.passiveTraits())))
                .setLore(lang.component("class_editor_gui.passive_traits_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(LORE_SLOT, CoreMenus.button(new ItemBuilder(Material.PAPER)
                .setName(lang.component("class_editor_gui.lore_slot_name", "count", current.lore().size()))
                .setLore(lang.component("class_editor_gui.lore_slot_lore"),
                        lang.component("chat_prompt_manager.clear_hint"))
                .build()));

        setItem(BACK_SLOT, CoreMenus.button(ItemBuilder.createCancelButton(lang.raw("class_editor_gui.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("class_editor_gui.prompt_name"), value -> replace(new PlayerClass(
                    current.id(), value, current.description(), current.baseAttributes(), current.passiveTraits(),
                    current.icon(), current.lore())));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "class_editor_gui.prompt_description",
                    value -> replace(new PlayerClass(
                    current.id(), current.displayName(), value, current.baseAttributes(), current.passiveTraits(),
                    current.icon(), current.lore())));
            return;
        }

        if (slot == ATTRIBUTES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "class_editor_gui.prompt_attributes", value ->
                    ChatFormats.read(player, lang, value, ChatFormats::attributes, attributes ->
                    replace(new PlayerClass(current.id(), current.displayName(), current.description(), attributes,
                    current.passiveTraits(), current.icon(), current.lore()))));
            return;
        }

        if (slot == PASSIVE_TRAITS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "class_editor_gui.prompt_passive_traits", value ->
                    ChatFormats.read(player, lang, value, line -> ChatFormats.list(line, ","), traits ->
                    replace(new PlayerClass(current.id(), current.displayName(), current.description(),
                    current.baseAttributes(), traits, current.icon(), current.lore()))));
            return;
        }

        if (slot == LORE_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "class_editor_gui.prompt_lore", value ->
                    ChatFormats.read(player, lang, value, line -> ChatFormats.list(line, ";"), lore ->
                    replace(new PlayerClass(current.id(), current.displayName(), current.description(),
                    current.baseAttributes(), current.passiveTraits(), current.icon(), lore))));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
