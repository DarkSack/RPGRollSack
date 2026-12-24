package com.sack.rpgroll.traps.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.traps.core.TrapAction;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ChatFormatsTest {

    @Test
    void whatIsNotUnderstoodIsRejected() {
        for (String id : List.of("../oro", "_oro", "a.b", "", " ")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id), id);
        }
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.material("no existe"));
        for (String action : List.of(" ", "power=2", "EXPLOSION power 2.5", "EXPLOSION =2")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.action(action), action);
        }
    }

    @Test
    void valuesComeOutAsTheFilesWriteThem() {
        assertEquals("foso_del_rey", ChatFormats.id(" Foso del rey "));
        assertEquals(Material.IRON_DOOR, ChatFormats.material("iron door"));
        assertNull(ChatFormats.materialOrNone(""));
        assertEquals(new TrapAction("EXPLOSION", Map.of("power", "2.5", "vacio", "", "a", "b=c")),
                ChatFormats.action(" explosion power=2.5  vacio= a=b=c "));
    }
}
