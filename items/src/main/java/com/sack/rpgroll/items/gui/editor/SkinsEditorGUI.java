package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemSkin;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

/** Editor de skins alternativas (apariencia sin afectar stats). */
public class SkinsEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "aspectos";
    public static final int SIZE = 45;
    public static final int ADD_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public SkinsEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.skins.title",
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

        for (int i = 0; i < session.skins.size() && i < 36; i++) {

            ItemSkin skin = session.skins.get(i);
            Material material = skin.material() != null ? parseMaterial(skin.material()) : Material.ARMOR_STAND;

            setItem(i, new ItemBuilder(material)
                    .setName(ComponentUtils.parse(skin.displayName()))
                    .setLore(lang.component("editor.skins.id_lore", "id", skin.id()),
                            lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.skins.add"))
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    private Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.ARMOR_STAND;
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < session.skins.size() && slot < 36) {
            if (event.isShiftClick()) {
                session.skins.remove(slot);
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
        session.chatPromptManager.prompt(player, lang.raw("editor.skins.prompt_add"), value -> ChatFormats.read(player,
                lang, value, line -> ChatFormats.skin(line, Material::isItem), skin -> session.skins.add(skin)));
    }

}
