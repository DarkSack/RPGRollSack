package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobTrigger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** Un botón por {@link MobTrigger}, abre la lista de acciones directas para ese evento. */
public class MobTriggersEditorGUI extends EditorMenu {

    static final String BACKGROUND = "disparadores";
    static final int SIZE = 27;
    static final int BACK_SLOT = 26;

    private final MobEditorSession session;
    private final List<MobTrigger> triggers = List.of(MobTrigger.values());

    public MobTriggersEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.triggers.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {
        for (int i = 0; i < triggers.size(); i++) {
            int count = session.triggers.getOrDefault(triggers.get(i), List.of()).size();
            setItem(i, item(count > 0 ? Material.COMPARATOR : Material.LEVER,
                    Component.text(triggers.get(i).name(), NamedTextColor.YELLOW),
                    lang.component("gui.triggers.count_lore", "count", count)));
        }
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        if (slot >= triggers.size()) {
            return;
        }

        MobTrigger trigger = triggers.get(slot);
        List<MobAction> actions = new ArrayList<>(session.triggers.getOrDefault(trigger, List.of()));
        session.triggers.put(trigger, actions);

        new MobActionListEditorGUI(player, lang.component("gui.triggers.actions_gui_title", "trigger", trigger.name()),
                actions, session, () -> new MobTriggersEditorGUI(player, session, onBack).open()).open();
    }

}
