package com.sack.rpgroll.furniture.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;

import org.junit.jupiter.api.Test;

class StationsTest {

    /** Un carpintero propio salía en el título como «station.maestro_vidriero». */
    @Test
    void aStationWithoutTranslationShowsItsId() {
        LangManager lang = mock(LangManager.class);
        when(lang.raw(anyString())).thenAnswer(call -> call.getArgument(0));
        when(lang.raw("station.tailor")).thenReturn("Sastre");

        assertEquals("Sastre", Stations.name(lang, "tailor"));
        assertEquals("Maestro vidriero", Stations.name(lang, "maestro_vidriero"));
        assertEquals("", Stations.name(lang, ""));
    }
}
