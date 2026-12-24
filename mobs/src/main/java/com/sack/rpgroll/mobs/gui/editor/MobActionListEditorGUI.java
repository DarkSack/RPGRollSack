package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.mobs.MobsPlugin;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.gui.ChatFormats;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Editor genérico de una lista de {@link MobAction} — reutilizado por
 * Skills y Triggers, ambos terminan en "una lista de acciones a
 * ejecutar". Sintaxis de alta: {@code TIPO clave=valor clave2=valor2}
 * (ej. {@code PARTICLE particle=FLAME count=10}), o solo {@code TIPO}
 * para una acción sin parámetros (ej. {@code HEAL}).
 */
public class MobActionListEditorGUI extends ListMenu {

    static final String BACKGROUND = "acciones";

    private final List<MobAction> actions;
    private final MobEditorSession session;

    /** {@code actions} se edita tal cual: quien la pasa se queda con los cambios. */
    public MobActionListEditorGUI(Player player, Component title, List<MobAction> actions, MobEditorSession session,
            Runnable onBack) {
        super(player, BACKGROUND, title, session.chatPromptManager, onBack, "gui.action_list.add",
                "gui.action_list.add_hint1", "gui.action_list.add_hint2");
        this.actions = actions;
        this.session = session;
    }

    @Override
    int count() {
        return actions.size();
    }

    @Override
    ItemStack icon(int index) {

        MobAction action = actions.get(index);

        List<Component> lore = new ArrayList<>();
        new TreeMap<>(action.params()).forEach((key, value) ->
                lore.add(Component.text(key + "=" + value, NamedTextColor.GRAY)));
        lore.add(lang.component("gui.common.shift_remove_dark"));

        return new ItemBuilder(Material.COMMAND_BLOCK)
                .setName(Component.text(action.type(), NamedTextColor.YELLOW)).setLore(lore).build();
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {
        if (event.isShiftClick()) {
            actions.remove(index);
            build();
        }
    }

    @Override
    void add() {
        ask("gui.action_list.prompt_add", line -> ChatFormats.action(line, type ->
                ((MobsPlugin) session.plugin).getActionRegistry().types().contains(type)), actions::add);
    }

}
