package com.sack.rpgroll.traps.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapTrigger;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrapTextsTest {

    private static TrapDefinition def() {
        return new TrapDefinition("landmine", "Mina YAML", "Explota", null, TrapTrigger.PRESSURE, null, 1,
                null, null, 0, -1, null, null, null);
    }

    @Test
    void nameFallsBackToYaml() {
        LangManager lang = mock(LangManager.class);
        // raw devuelve la clave misma cuando no existe.
        when(lang.raw("trap.landmine.name")).thenReturn("trap.landmine.name");
        assertEquals("Mina YAML", TrapTexts.name(lang, def()));

        when(lang.raw("trap.landmine.name")).thenReturn("Mina traducida");
        assertEquals("Mina traducida", TrapTexts.name(lang, def()));
    }

    @Test
    void loreFallsBackToDescriptionAndSplitsLines() {
        LangManager lang = mock(LangManager.class);
        when(lang.raw("trap.landmine.lore")).thenReturn("trap.landmine.lore");
        assertEquals(List.of("Explota"), TrapTexts.lore(lang, def()));

        when(lang.raw("trap.landmine.lore")).thenReturn("Uno\nDos");
        assertEquals(List.of("Uno", "Dos"), TrapTexts.lore(lang, def()));
    }
}
