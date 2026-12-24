package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Lista de skills del mob — click abre el editor de esa skill, shift-click la elimina. */
public class SkillsEditorGUI extends ListMenu {

    static final String BACKGROUND = "habilidades";

    private final MobEditorSession session;

    public SkillsEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.skills.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.skills.add");
        this.session = session;
    }

    @Override
    int count() {
        return session.skills.size();
    }

    @Override
    ItemStack icon(int index) {
        MobSkill skill = session.skills.get(index);
        return item(Material.BLAZE_POWDER, ComponentUtils.parse(skill.displayName()),
                lang.component("gui.skills.id_lore", "id", skill.id()),
                lang.component("gui.skills.trigger_lore", "trigger",
                        skill.trigger() != null ? skill.trigger() : lang.raw("gui.skill_edit.passive")),
                lang.component("gui.skills.cooldown_chance_lore", "seconds", number(skill.cooldownMillis() / 1000.0),
                        "chance", number(skill.chance())),
                lang.component("gui.skills.actions_lore", "count", skill.actions().size()),
                lang.component("gui.common.click_edit_shift_remove"));
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {

        if (event.isShiftClick()) {
            List<MobSkill> updated = new ArrayList<>(session.skills);
            updated.remove(index);
            session.skills = updated;
            build();
            return;
        }

        new SkillEditGUI(player, session, index, () -> new SkillsEditorGUI(player, session, onBack).open()).open();
    }

    @Override
    void add() {
        ask("gui.skills.prompt_add", ChatFormats::id, id -> {
            List<MobSkill> updated = new ArrayList<>(session.skills);
            updated.add(new MobSkill(id, id, null, 0, 100.0, List.of(), List.of()));
            session.skills = updated;
        });
    }

}
