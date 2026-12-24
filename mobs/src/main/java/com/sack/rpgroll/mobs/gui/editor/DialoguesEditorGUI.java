package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobDialogueLine;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.gui.ChatFormats;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lista de líneas de diálogo. Alta en dos pasos: primero a qué se asocia
 * ({@code trigger:SPAWN}, {@code phase:enraged} o {@code -}), luego
 * el texto.
 */
public class DialoguesEditorGUI extends ListMenu {

    static final String BACKGROUND = "dialogos";

    private final MobEditorSession session;

    public DialoguesEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.dialogues.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.dialogues.add");
        this.session = session;
    }

    @Override
    int count() {
        return session.dialogues.size();
    }

    @Override
    ItemStack icon(int index) {
        MobDialogueLine line = session.dialogues.get(index);
        Component association = line.phaseId() != null
                ? lang.component("gui.dialogues.assoc_phase", "phase", line.phaseId())
                : line.trigger() != null
                        ? lang.component("gui.dialogues.assoc_trigger", "trigger", line.trigger())
                        : lang.component("gui.dialogues.assoc_none");
        return item(Material.WRITABLE_BOOK, association, Component.text(line.text(), NamedTextColor.GRAY),
                lang.component("gui.common.shift_remove_dark"));
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {
        if (event.isShiftClick()) {
            List<MobDialogueLine> updated = new ArrayList<>(session.dialogues);
            updated.remove(index);
            session.dialogues = updated;
            build();
        }
    }

    @Override
    void add() {
        ask("gui.dialogues.prompt_assoc", this::association, association ->
                ask("gui.dialogues.prompt_text", ChatFormats::text, text -> {
                    List<MobDialogueLine> updated = new ArrayList<>(session.dialogues);
                    updated.add(new MobDialogueLine(association.trigger(), association.phaseId(), text));
                    session.dialogues = updated;
                }));
    }

    /** Una línea todavía sin texto, con aquello a lo que va asociada. */
    private MobDialogueLine association(String line) {
        String value = line.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.equals("-") || lower.equals("ninguno")) {
            return new MobDialogueLine(null, null, "");
        }
        if (lower.startsWith("trigger:")) {
            return new MobDialogueLine(ChatFormats.constant(MobTrigger.class, value.substring(8)), null, "");
        }
        String phase = lower.startsWith("phase:") ? value.substring(6).trim() : "";
        if (session.phases.stream().noneMatch(p -> p.id().equals(phase))) {
            throw new IllegalArgumentException(line);
        }
        return new MobDialogueLine(null, phase, "");
    }

}
