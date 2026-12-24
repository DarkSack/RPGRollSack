package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemAbility;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Lista de habilidades activas/pasivas del ítem — click abre el detalle, shift-click la quita. */
public class AbilitiesEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "habilidades";
    public static final int SIZE = 45;
    public static final int ADD_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public AbilitiesEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.abilities.title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        for (int slot = 36; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        for (int i = 0; i < session.abilities.size() && i < 36; i++) {

            ItemAbility ability = session.abilities.get(i);

            setItem(i, new ItemBuilder(ability.passive() ? Material.BEACON : Material.BLAZE_POWDER)
                    .setName(ComponentUtils.parse(ability.displayName()))
                    .setLore(ability.passive()
                                    ? lang.component("editor.abilities.passive")
                                    : lang.component("editor.abilities.active", "trigger", ability.trigger()),
                            lang.component("editor.abilities.action_count", "count", ability.actions().size()),
                            lang.component("editor.abilities.hint"))
                    .build());
        }

        setItem(ADD_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.abilities.add"))
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < session.abilities.size() && slot < 36) {

            if (event.isShiftClick()) {
                session.abilities.remove(slot);
                build();
            } else {
                new AbilityEditGUI(player, session, slot, this::reopen).open();
            }
            return;
        }

        if (slot == ADD_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        session.chatPromptManager.prompt(player, lang.raw("editor.abilities.prompt_new"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> session.abilities.add(new ItemAbility(id,
                id, true, null, 0, List.of(), List.of()))));
    }

    private void reopen() {
        new AbilitiesEditorGUI(player, session, onBack).open();
    }

}
