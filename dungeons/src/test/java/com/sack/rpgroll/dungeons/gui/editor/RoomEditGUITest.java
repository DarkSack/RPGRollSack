package com.sack.rpgroll.dungeons.gui.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonTrigger;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class RoomEditGUITest {

    /** Con una sala sin eventos, el botón no abría nada: «Specified map is empty». */
    @Test
    void aRoomWithoutEventsCanGetItsFirstOne() {
        List<DungeonAction> actions = List.of(new DungeonAction("MESSAGE", Map.of("value", "hola")));

        Map<DungeonTrigger, List<DungeonAction>> events = RoomEditGUI.editable(Map.of());
        events.put(DungeonTrigger.ROOM_ENTER, actions);

        assertEquals(Map.of(DungeonTrigger.ROOM_ENTER, actions), events);
        assertEquals(events, RoomEditGUI.editable(events));
    }
}
