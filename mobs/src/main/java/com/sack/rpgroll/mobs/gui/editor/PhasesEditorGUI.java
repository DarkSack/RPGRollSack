package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.gui.ChatFormats;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lista de fases de jefe — click abre el editor de esa fase, shift-click la elimina. */
public class PhasesEditorGUI extends ListMenu {

    static final String BACKGROUND = "fases";

    private final MobEditorSession session;

    public PhasesEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.phases.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.phases.add");
        this.session = session;
    }

    @Override
    int count() {
        return session.phases.size();
    }

    @Override
    ItemStack icon(int index) {
        MobPhase phase = session.phases.get(index);
        return item(Material.NETHER_STAR, lang.component("gui.phases.entry_label", "id", phase.id(), "threshold",
                number(phase.healthThresholdPercent())),
                lang.component("gui.phases.entry_counts", "skills", phase.skills().size(), "multipliers",
                        phase.statMultipliers().size()),
                lang.component("gui.common.click_edit_shift_remove"));
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {

        if (event.isShiftClick()) {
            List<MobPhase> updated = new ArrayList<>(session.phases);
            updated.remove(index);
            session.phases = updated;
            build();
            return;
        }

        new PhaseEditGUI(player, session, index, () -> new PhasesEditorGUI(player, session, onBack).open()).open();
    }

    @Override
    void add() {
        ask("gui.phases.prompt_add", ChatFormats::id, id -> {
            List<MobPhase> updated = new ArrayList<>(session.phases);
            updated.add(new MobPhase(id, 50.0, Map.of(), List.of(), null, null, null, null));
            session.phases = updated;
        });
    }

}
