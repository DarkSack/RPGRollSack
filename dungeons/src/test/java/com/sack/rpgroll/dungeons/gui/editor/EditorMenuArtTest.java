package com.sack.rpgroll.dungeons.gui.editor;

import static com.sack.rpgroll.dungeons.gui.MenuArt.assertHoles;
import static com.sack.rpgroll.dungeons.gui.MenuArt.assertPlates;

import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.core.DungeonTrigger;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.stream.IntStream;

/** Si una casilla cambia en el editor y no en el dibujo, se pulsaría al lado del botón. */
class EditorMenuArtTest {

    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        assertPlates(DungeonEditorHubGUI.ID, DungeonEditorHubGUI.SIZE, DungeonEditorHubGUI.PREVIEW_SLOT,
                DungeonEditorHubGUI.INFO_SLOT, DungeonEditorHubGUI.REGION_SLOT, DungeonEditorHubGUI.ROOMS_SLOT,
                DungeonEditorHubGUI.DIFFICULTIES_SLOT, DungeonEditorHubGUI.LOOT_SLOT, DungeonEditorHubGUI.TRIGGERS_SLOT,
                DungeonEditorHubGUI.CHECKPOINTS_SLOT, DungeonEditorHubGUI.SAVE_SLOT, DungeonEditorHubGUI.CANCEL_SLOT);
        assertPlates(InfoEditorGUI.ID, InfoEditorGUI.SIZE, InfoEditorGUI.NAME_SLOT, InfoEditorGUI.CATEGORY_SLOT,
                InfoEditorGUI.ICON_SLOT, InfoEditorGUI.DESCRIPTION_SLOT, InfoEditorGUI.LEVEL_SLOT,
                InfoEditorGUI.MIN_PLAYERS_SLOT, InfoEditorGUI.MAX_PLAYERS_SLOT, InfoEditorGUI.ESTIMATED_MINUTES_SLOT,
                InfoEditorGUI.COOLDOWN_SLOT, InfoEditorGUI.REPEATABLE_SLOT, InfoEditorGUI.ADD_TAG_SLOT,
                InfoEditorGUI.BACK_SLOT);
        assertPlates(DifficultiesEditorGUI.ID, DifficultiesEditorGUI.SIZE, DifficultiesEditorGUI.ADD_SLOT,
                DifficultiesEditorGUI.BACK_SLOT);
        assertPlates(RoomsEditorGUI.ID, RoomsEditorGUI.SIZE, RoomsEditorGUI.ADD_SLOT, RoomsEditorGUI.MOVE_UP_SLOT,
                RoomsEditorGUI.MOVE_DOWN_SLOT, RoomsEditorGUI.BACK_SLOT);
        assertPlates(RoomEditGUI.ID, RoomEditGUI.SIZE, RoomEditGUI.ID_SLOT, RoomEditGUI.TYPE_SLOT,
                RoomEditGUI.ENTRY_POINT_SLOT, RoomEditGUI.BOSS_SLOT, RoomEditGUI.OBJECTIVES_SLOT, RoomEditGUI.WAVES_SLOT,
                RoomEditGUI.EVENTS_SLOT, RoomEditGUI.BACK_SLOT);
        assertPlates(CheckpointsReviveEditorGUI.ID, CheckpointsReviveEditorGUI.SIZE,
                CheckpointsReviveEditorGUI.CHECKPOINT_MODE_SLOT, CheckpointsReviveEditorGUI.SHARED_LIVES_SLOT,
                CheckpointsReviveEditorGUI.MAX_RETRIES_SLOT, CheckpointsReviveEditorGUI.RETRY_DELAY_SLOT,
                CheckpointsReviveEditorGUI.REVIVE_MODE_SLOT, CheckpointsReviveEditorGUI.REVIVE_TIMER_SLOT,
                CheckpointsReviveEditorGUI.REVIVE_ITEM_SLOT, CheckpointsReviveEditorGUI.BACK_SLOT);
        assertPlates(RegionEditorGUI.ID, RegionEditorGUI.SIZE, RegionEditorGUI.CORNER1_SLOT,
                RegionEditorGUI.CORNER2_SLOT, RegionEditorGUI.LOBBY_SLOT, RegionEditorGUI.BACK_SLOT);
        assertPlates(DungeonLootEditorGUI.ID, DungeonLootEditorGUI.SIZE, DungeonLootEditorGUI.ADD_SLOT,
                DungeonLootEditorGUI.BACK_SLOT);
        assertPlates(WavesEditorGUI.ID, WavesEditorGUI.SIZE, WavesEditorGUI.ADD_SLOT, WavesEditorGUI.BACK_SLOT);
        assertPlates(ObjectivesEditorGUI.ID, ObjectivesEditorGUI.SIZE, ObjectivesEditorGUI.ADD_SLOT,
                ObjectivesEditorGUI.BACK_SLOT);
        assertPlates(DungeonActionListEditorGUI.ID, DungeonActionListEditorGUI.SIZE, DungeonActionListEditorGUI.ADD_SLOT,
                DungeonActionListEditorGUI.BACK_SLOT);
    }

    /** Un modificador nuevo en el enumerado necesita su placa. */
    @Test
    void everyModifierHasItsPlate() throws IOException {
        IntStream fixed = IntStream.of(DifficultyEditGUI.NAME_SLOT, DifficultyEditGUI.HEALTH_SLOT,
                DifficultyEditGUI.DAMAGE_SLOT, DifficultyEditGUI.LOOT_SLOT, DifficultyEditGUI.BACK_SLOT);
        IntStream modifiers = IntStream.range(0, DungeonModifierType.values().length)
                .map(i -> DifficultyEditGUI.MODIFIERS_START_SLOT + i);
        assertPlates(DifficultyEditGUI.ID, DifficultyEditGUI.SIZE, IntStream.concat(fixed, modifiers).toArray());
    }

    /** Un disparador nuevo en el enumerado necesita su hueco, en los de la mazmorra y en los de la sala. */
    @Test
    void everyTriggerHasItsHole() throws IOException {
        int last = DungeonTrigger.values().length - 1;
        assertHoles(DungeonTriggersEditorGUI.ID, DungeonTriggersEditorGUI.SIZE, 0, last);
        assertHoles(RoomEventsEditorGUI.ID, RoomEventsEditorGUI.SIZE, 0, last);
        assertPlates(DungeonTriggersEditorGUI.ID, DungeonTriggersEditorGUI.SIZE, DungeonTriggersEditorGUI.BACK_SLOT);
        assertPlates(RoomEventsEditorGUI.ID, RoomEventsEditorGUI.SIZE, RoomEventsEditorGUI.BACK_SLOT);
    }

    @Test
    void theListsHaveTheirHoles() throws IOException {
        for (String id : new String[] {RoomsEditorGUI.ID, DungeonLootEditorGUI.ID, WavesEditorGUI.ID,
                ObjectivesEditorGUI.ID, DungeonActionListEditorGUI.ID}) {
            assertHoles(id, 45, 0, 35);
        }
        assertHoles(DifficultiesEditorGUI.ID, DifficultiesEditorGUI.SIZE, 0, 17);
        assertHoles(InfoEditorGUI.ID, InfoEditorGUI.SIZE, InfoEditorGUI.TAGS_START_SLOT, InfoEditorGUI.TAGS_START_SLOT + 5);
    }
}
