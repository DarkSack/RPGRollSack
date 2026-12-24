package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemEffectDef;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/** Editor de efectos de poción aplicados mientras el ítem está equipado. */
public class EffectsEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "efectos";
    public static final int SIZE = 45;
    public static final int ADD_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public EffectsEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.effects.title",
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

        for (int i = 0; i < session.effects.size() && i < 36; i++) {

            ItemEffectDef effect = session.effects.get(i);

            setItem(i, new ItemBuilder(Material.POTION)
                    .setName(Component.text(effect.potion() + " " + effect.amplifier(), NamedTextColor.LIGHT_PURPLE))
                    .setLore(lang.component("editor.effects.while_equipped",
                                    "value", effect.requiresHeld() ? lang.raw("editor.common.yes") : lang.raw("editor.common.no")),
                            lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.effects.add"))
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < session.effects.size() && slot < 36) {
            if (event.isShiftClick()) {
                session.effects.remove(slot);
                build();
            }
            return;
        }

        if (slot == ADD_SLOT) {
            promptAdd();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAdd() {
        session.chatPromptManager.prompt(player, lang.raw("editor.effects.prompt_add"), value ->
                ChatFormats.read(player, lang, value, line -> ChatFormats.effect(line, EffectsEditorGUI::isEffect),
                effect -> session.effects.add(effect)));
    }

    private static boolean isEffect(String id) {
        NamespacedKey key = NamespacedKey.fromString(id.toLowerCase(Locale.ROOT));
        return key != null && Registry.EFFECT.get(key) != null;
    }
}
