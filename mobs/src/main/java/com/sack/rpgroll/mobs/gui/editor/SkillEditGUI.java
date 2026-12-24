package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.MobMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** Edita una {@link MobSkill} puntual dentro de {@code session.skills.get(index)}. */
public class SkillEditGUI extends EditorMenu {

    static final String BACKGROUND = "habilidad";
    static final int SIZE = 36;

    static final int NAME_SLOT = 10;
    static final int ID_SLOT = 11;
    static final int TRIGGER_SLOT = 12;
    static final int COOLDOWN_SLOT = 13;
    static final int CHANCE_SLOT = 14;
    static final int CONDITIONS_SLOT = 15;
    static final int ACTIONS_SLOT = 16;

    static final int BACK_SLOT = 31;

    private final MobEditorSession session;
    private final int index;

    public SkillEditGUI(Player player, MobEditorSession session, int index, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.skill_edit.title", "id",
                session.skills.get(index).id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
        this.index = index;
    }

    private MobSkill skill() {
        return session.skills.get(index);
    }

    @Override
    void draw() {

        MobSkill skill = skill();

        button(NAME_SLOT, Material.NAME_TAG, lang.component("gui.skill_edit.name_label", "name", skill.displayName()),
                lang.component("gui.common.click_new_value"));

        button(ID_SLOT, Material.PAPER, lang.component("gui.skill_edit.id_label", "id", skill.id()),
                lang.component("gui.common.click_new_value"));

        button(TRIGGER_SLOT, Material.COMPARATOR, lang.component("gui.skill_edit.trigger_label", "trigger",
                skill.trigger() != null ? skill.trigger() : lang.raw("gui.skill_edit.passive")),
                lang.component("gui.common.click_next"));

        button(COOLDOWN_SLOT, Material.CLOCK, lang.component("gui.skill_edit.cooldown_label", "seconds",
                number(skill.cooldownMillis() / 1000.0)), lang.component("gui.skill_edit.cooldown_hint1"),
                lang.component("gui.skill_edit.cooldown_hint2"));

        button(CHANCE_SLOT, Material.GOLD_NUGGET, lang.component("gui.skill_edit.chance_label", "chance",
                number(skill.chance())), lang.component("gui.skill_edit.chance_hint1"),
                lang.component("gui.skill_edit.chance_hint2"));

        List<Component> conditions = new ArrayList<>();
        skill.conditions().forEach(condition -> conditions.add(Component.text(condition, NamedTextColor.GRAY)));
        conditions.add(lang.component("gui.common.click_write_shift_remove"));
        setItem(CONDITIONS_SLOT, MobMenus.button(new ItemBuilder(Material.BOOK)
                .setName(lang.component("gui.skill_edit.conditions_label", "count", skill.conditions().size()))
                .setLore(conditions).build()));

        button(ACTIONS_SLOT, Material.COMMAND_BLOCK, lang.component("gui.skill_edit.actions_label", "count",
                skill.actions().size()), lang.component("gui.skill_edit.actions_hint"));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        MobSkill skill = skill();

        if (slot == NAME_SLOT) {
            ask("gui.common.prompt_new_name", ChatFormats::text, name -> replace(skill.id(), name, skill.trigger(),
                    skill.cooldownMillis(), skill.chance(), skill.conditions(), skill.actions()));
        } else if (slot == ID_SLOT) {
            ask("gui.common.prompt_new_id_generic", ChatFormats::id, id -> replace(id, skill.displayName(),
                    skill.trigger(), skill.cooldownMillis(), skill.chance(), skill.conditions(), skill.actions()));
        } else if (slot == TRIGGER_SLOT) {
            replace(skill.id(), skill.displayName(), nextTrigger(skill.trigger()), skill.cooldownMillis(),
                    skill.chance(), skill.conditions(), skill.actions());
        } else if (slot == COOLDOWN_SLOT) {
            long cooldown = Math.max(0, skill.cooldownMillis() + (long) delta(event.getClick(), 1000, 10_000));
            replace(skill.id(), skill.displayName(), skill.trigger(), cooldown, skill.chance(), skill.conditions(),
                    skill.actions());
        } else if (slot == CHANCE_SLOT) {
            // MobSkill trata chance <= 0 como "sin configurar" y lo resetea a 100 —
            // el mínimo real editable es 1%, no 0.
            double chance = Math.clamp(ChatFormats.step(skill.chance(), delta(event.getClick(), 5, 25)), 1, 100);
            replace(skill.id(), skill.displayName(), skill.trigger(), skill.cooldownMillis(), chance,
                    skill.conditions(), skill.actions());
        } else if (slot == CONDITIONS_SLOT) {
            askOrClear(event, "gui.skill_edit.prompt_conditions", ChatFormats::conditions, conditions ->
                    replace(skill.id(), skill.displayName(), skill.trigger(), skill.cooldownMillis(), skill.chance(),
                            conditions, skill.actions()));
        } else if (slot == ACTIONS_SLOT) {
            List<MobAction> actions = new ArrayList<>(skill.actions());
            new MobActionListEditorGUI(player, lang.component("gui.skill_edit.actions_gui_title", "name",
                    skill.displayName()), actions, session, () -> {
                        replace(skill.id(), skill.displayName(), skill.trigger(), skill.cooldownMillis(),
                                skill.chance(), skill.conditions(), actions);
                        new SkillEditGUI(player, session, index, onBack).open();
                    }).open();
        }
    }

    private MobTrigger nextTrigger(MobTrigger current) {

        MobTrigger[] values = MobTrigger.values();

        if (current == null) {
            return values[0];
        }

        int next = current.ordinal() + 1;
        return next >= values.length ? null : values[next];
    }

    private void replace(String id, String name, MobTrigger trigger, long cooldownMillis, double chance,
            List<String> conditions, List<MobAction> actions) {
        session.replaceSkill(index, new MobSkill(id, name, trigger, cooldownMillis, chance, conditions, actions));
        build();
    }

}
