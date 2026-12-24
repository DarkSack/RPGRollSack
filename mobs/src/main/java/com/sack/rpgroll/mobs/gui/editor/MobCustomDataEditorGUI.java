package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.gui.ChatFormats;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Pares clave-valor libres para que otros addons lean datos propios del mob. */
public class MobCustomDataEditorGUI extends ListMenu {

    static final String BACKGROUND = "datos";

    private final MobEditorSession session;

    public MobCustomDataEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.custom_data.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.custom_data.add",
                "gui.custom_data.add_hint");
        this.session = session;
    }

    private List<String> keys() {
        return List.copyOf(session.customData.keySet());
    }

    @Override
    int count() {
        return session.customData.size();
    }

    @Override
    ItemStack icon(int index) {
        String key = keys().get(index);
        return item(Material.PAPER, lang.component("gui.custom_data.entry_label", "key", key, "value",
                session.customData.get(key)), lang.component("gui.common.shift_remove_dark"));
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {
        if (event.isShiftClick()) {
            session.customData.remove(keys().get(index));
            build();
        }
    }

    @Override
    void add() {
        ask("gui.custom_data.prompt_add", ChatFormats::entry, data ->
                session.customData.put(data.getKey(), data.getValue()));
    }

}
