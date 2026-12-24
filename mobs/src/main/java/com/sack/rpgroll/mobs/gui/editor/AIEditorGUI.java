package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.AIBehaviorDef;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.Strip;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor de comportamiento: objetivos de IA (en orden de prioridad),
 * rango de aggro, % de huida, velocidad, puntos de patrulla y región a
 * proteger.
 */
public class AIEditorGUI extends EditorMenu {

    static final String BACKGROUND = "ia";
    static final int SIZE = 45;

    private static final String[] AVAILABLE_GOALS = {
            "ATTACK_PLAYERS", "FLEE", "PATROL", "GUARD_REGION", "DEFEND_ALLY", "FOLLOW_LEADER", "STAY_STILL"
    };

    static final int AGGRO_RANGE_SLOT = 9;
    static final int FLEE_HEALTH_SLOT = 10;
    static final int MOVE_SPEED_SLOT = 11;
    static final int GUARD_REGION_SLOT = 12;
    static final int ADD_PATROL_SLOT = 26;
    static final int BACK_SLOT = 44;

    private final MobEditorSession session;
    private final Strip patrol = new Strip(18, 8);

    public AIEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.ai.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {

        AIBehaviorDef ai = session.ai;

        for (int i = 0; i < AVAILABLE_GOALS.length; i++) {
            String goal = AVAILABLE_GOALS[i];
            int priority = ai.goals().indexOf(goal);
            setItem(i, item(priority >= 0 ? Material.COMPASS : Material.GRAY_DYE, priority >= 0
                    ? lang.component("gui.ai.goal_active", "goal", goal, "priority", priority + 1)
                    : lang.component("gui.ai.goal_inactive", "goal", goal),
                    lang.component("gui.ai.goal_hint1"), lang.component("gui.common.shift_remove_hint")));
        }

        button(AGGRO_RANGE_SLOT, Material.SPYGLASS, lang.component("gui.ai.aggro_range_label", "value",
                number(ai.aggroRange())), lang.component("gui.ai.aggro_hint1"), lang.component("gui.ai.aggro_hint2"));

        button(FLEE_HEALTH_SLOT, Material.FEATHER, lang.component("gui.ai.flee_label", "value",
                number(ai.fleeHealthPercent())), lang.component("gui.ai.flee_note"),
                lang.component("gui.ai.flee_hint"));

        button(MOVE_SPEED_SLOT, Material.SUGAR, lang.component("gui.ai.speed_label", "value", number(ai.moveSpeed())),
                lang.component("gui.ai.speed_hint1"), lang.component("gui.ai.speed_hint2"));

        button(GUARD_REGION_SLOT, Material.OAK_FENCE_GATE, lang.component("gui.ai.guard_region_label", "value",
                ai.guardRegionId() != null ? ai.guardRegionId() : lang.raw("gui.phase_edit.none_feminine")),
                lang.component("gui.ai.guard_region_hint"), lang.component("gui.common.shift_remove_hint"));

        drawStrip(patrol, ai.patrolPoints().size(), i -> item(Material.MAP,
                lang.component("gui.ai.patrol_point_label", "index", i + 1, "point", ai.patrolPoints().get(i)),
                lang.component("gui.common.shift_remove_dark")));

        button(ADD_PATROL_SLOT, Material.EMERALD, lang.component("gui.ai.add_patrol"),
                lang.component("gui.ai.add_patrol_hint"));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        AIBehaviorDef ai = session.ai;

        if (slot < AVAILABLE_GOALS.length) {
            toggleGoal(AVAILABLE_GOALS[slot], event.isShiftClick());
        } else if (slot == AGGRO_RANGE_SLOT) {
            replace(with(ai.goals(), Math.max(1, ChatFormats.step(ai.aggroRange(), delta(event.getClick(), 1, 5))),
                    ai.fleeHealthPercent(), ai.moveSpeed(), ai.patrolPoints(), ai.guardRegionId()));
        } else if (slot == FLEE_HEALTH_SLOT) {
            replace(with(ai.goals(), ai.aggroRange(),
                    Math.clamp(ChatFormats.step(ai.fleeHealthPercent(), delta(event.getClick(), 5, 25)), 0, 100),
                    ai.moveSpeed(), ai.patrolPoints(), ai.guardRegionId()));
        } else if (slot == MOVE_SPEED_SLOT) {
            replace(with(ai.goals(), ai.aggroRange(), ai.fleeHealthPercent(),
                    Math.max(0.1, ChatFormats.step(ai.moveSpeed(), delta(event.getClick(), 0.1, 0.5))),
                    ai.patrolPoints(), ai.guardRegionId()));
        } else if (slot == GUARD_REGION_SLOT) {
            askOrClear(event, "gui.common.prompt_region_id", ChatFormats.orNull(ChatFormats::text), region ->
                    replace(with(ai.goals(), ai.aggroRange(), ai.fleeHealthPercent(), ai.moveSpeed(),
                            ai.patrolPoints(), region)));
        } else if (slot == ADD_PATROL_SLOT) {
            ask("gui.ai.prompt_coords", ChatFormats::point, point -> {
                List<String> points = new ArrayList<>(ai.patrolPoints());
                points.add(point);
                patrolPoints(points);
            });
        } else {
            clickStrip(event, patrol, ai.patrolPoints().size(), index -> {
                List<String> points = new ArrayList<>(ai.patrolPoints());
                points.remove(index);
                patrolPoints(points);
            });
        }
    }

    private void toggleGoal(String goal, boolean remove) {

        List<String> goals = new ArrayList<>(session.ai.goals());

        if (remove) {
            goals.remove(goal);
        } else if (!goals.contains(goal)) {
            goals.add(goal);
        }

        AIBehaviorDef ai = session.ai;
        replace(with(goals, ai.aggroRange(), ai.fleeHealthPercent(), ai.moveSpeed(), ai.patrolPoints(),
                ai.guardRegionId()));
    }

    private void patrolPoints(List<String> points) {
        AIBehaviorDef ai = session.ai;
        session.ai = with(ai.goals(), ai.aggroRange(), ai.fleeHealthPercent(), ai.moveSpeed(), points,
                ai.guardRegionId());
    }

    private void replace(AIBehaviorDef updated) {
        session.ai = updated;
        build();
    }

    /** Lo que no se edita aquí (melee y perfil) se conserva. */
    private AIBehaviorDef with(List<String> goals, double aggroRange, double fleeHealthPercent, double moveSpeed,
            List<String> patrolPoints, String guardRegionId) {
        return new AIBehaviorDef(goals, aggroRange, fleeHealthPercent, moveSpeed, patrolPoints, guardRegionId,
                session.ai.melee(), session.ai.meleeCooldownMillis(), session.ai.profile());
    }

}
