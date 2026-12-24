package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.gui.MenuArt;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

/** Cada botón de los editores está donde lo dibuja tools/mobs/menus.py. */
class EditorArtTest {

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        MenuArt.assertMenu(MobEditorHubGUI.BACKGROUND, MobEditorHubGUI.SIZE, 0, MobEditorHubGUI.PREVIEW_SLOT,
                MobEditorHubGUI.IDENTITY_SLOT, MobEditorHubGUI.MODEL_SLOT, MobEditorHubGUI.STATS_SLOT,
                MobEditorHubGUI.RESIST_SLOT, MobEditorHubGUI.AI_SLOT, MobEditorHubGUI.SKILLS_SLOT,
                MobEditorHubGUI.TRIGGERS_SLOT, MobEditorHubGUI.PHASES_SLOT, MobEditorHubGUI.LOOT_SLOT,
                MobEditorHubGUI.BOSSBAR_SLOT, MobEditorHubGUI.DIALOGUES_SLOT,
                MobEditorHubGUI.SPAWN_RULES_SLOT, MobEditorHubGUI.CUSTOM_DATA_SLOT, MobEditorHubGUI.SAVE_SLOT,
                MobEditorHubGUI.CANCEL_SLOT);
        MenuArt.assertMenu(IdentityEditorGUI.BACKGROUND, IdentityEditorGUI.SIZE, 0,
                IdentityEditorGUI.NAME_SLOT, IdentityEditorGUI.NAME_COLOR_SLOT,
                IdentityEditorGUI.CATEGORY_SLOT, IdentityEditorGUI.LEVEL_SLOT, IdentityEditorGUI.RARITY_SLOT,
                IdentityEditorGUI.DESCRIPTION_SLOT, IdentityEditorGUI.ADD_TAG_SLOT,
                IdentityEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(ModelEditorGUI.BACKGROUND, ModelEditorGUI.SIZE, 0, ModelEditorGUI.BASE_TYPE_SLOT,
                ModelEditorGUI.SCALE_SLOT, ModelEditorGUI.GLOW_SLOT, ModelEditorGUI.INVISIBLE_SLOT,
                ModelEditorGUI.MODEL_ENGINE_SLOT, ModelEditorGUI.SKINS_SLOT, ModelEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(ResistancesEditorGUI.BACKGROUND, ResistancesEditorGUI.SIZE, 0,
                ResistancesEditorGUI.ADD_CUSTOM_RESISTANCE_SLOT, ResistancesEditorGUI.ADD_WEAKNESS_SLOT,
                ResistancesEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(AIEditorGUI.BACKGROUND, AIEditorGUI.SIZE, 0, AIEditorGUI.AGGRO_RANGE_SLOT,
                AIEditorGUI.FLEE_HEALTH_SLOT, AIEditorGUI.MOVE_SPEED_SLOT, AIEditorGUI.GUARD_REGION_SLOT,
                AIEditorGUI.ADD_PATROL_SLOT, AIEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(SkillEditGUI.BACKGROUND, SkillEditGUI.SIZE, 0, SkillEditGUI.NAME_SLOT,
                SkillEditGUI.ID_SLOT, SkillEditGUI.TRIGGER_SLOT, SkillEditGUI.COOLDOWN_SLOT,
                SkillEditGUI.CHANCE_SLOT, SkillEditGUI.CONDITIONS_SLOT, SkillEditGUI.ACTIONS_SLOT,
                SkillEditGUI.BACK_SLOT);
        MenuArt.assertMenu(MobTriggersEditorGUI.BACKGROUND, MobTriggersEditorGUI.SIZE,
                MobTrigger.values().length, MobTriggersEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(PhaseEditGUI.BACKGROUND, PhaseEditGUI.SIZE, 0, PhaseEditGUI.ID_SLOT,
                PhaseEditGUI.THRESHOLD_SLOT, PhaseEditGUI.BOSSBAR_COLOR_SLOT, PhaseEditGUI.BOSSBAR_TITLE_SLOT,
                PhaseEditGUI.DIALOGUE_SLOT, PhaseEditGUI.PARTICLE_SLOT, PhaseEditGUI.ADD_MULTIPLIER_SLOT,
                PhaseEditGUI.ADD_SKILL_SLOT, PhaseEditGUI.BACK_SLOT);
        MenuArt.assertMenu(BossBarEditorGUI.BACKGROUND, BossBarEditorGUI.SIZE, 0,
                BossBarEditorGUI.ENABLED_SLOT, BossBarEditorGUI.COLOR_SLOT, BossBarEditorGUI.STYLE_SLOT,
                BossBarEditorGUI.TITLE_SLOT, BossBarEditorGUI.BACK_SLOT);
        MenuArt.assertMenu(SpawnRulesEditorGUI.BACKGROUND, SpawnRulesEditorGUI.SIZE, 0,
                SpawnRulesEditorGUI.NATURAL_SPAWN_SLOT, SpawnRulesEditorGUI.MIN_HEIGHT_SLOT,
                SpawnRulesEditorGUI.MAX_HEIGHT_SLOT, SpawnRulesEditorGUI.HOUR_RANGE_SLOT,
                SpawnRulesEditorGUI.WEATHER_SLOT, SpawnRulesEditorGUI.MIN_DISTANCE_SLOT,
                SpawnRulesEditorGUI.SPAWN_WEIGHT_SLOT, SpawnRulesEditorGUI.ADD_BIOME_SLOT,
                SpawnRulesEditorGUI.ADD_WORLD_SLOT, SpawnRulesEditorGUI.ADD_REGION_SLOT,
                SpawnRulesEditorGUI.BACK_SLOT);
    }

    @Test
    void theListsDrawTheirButtons() throws IOException {
        for (String list : List.of(MobStatsEditorGUI.BACKGROUND, SkillsEditorGUI.BACKGROUND,
                MobActionListEditorGUI.BACKGROUND, PhasesEditorGUI.BACKGROUND, LootEditorGUI.BACKGROUND,
                DialoguesEditorGUI.BACKGROUND, MobCustomDataEditorGUI.BACKGROUND, MobSkinsEditorGUI.BACKGROUND)) {
            MenuArt.assertMenu(list, ListMenu.SIZE, ListMenu.PAGE, ListMenu.ADD_SLOT, ListMenu.BACK_SLOT);
        }
    }
}
