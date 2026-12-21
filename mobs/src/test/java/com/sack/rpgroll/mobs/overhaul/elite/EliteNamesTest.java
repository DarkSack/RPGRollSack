package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EliteNamesTest {

    private final LangManager lang = mock(LangManager.class);
    private final EliteNames names = new EliteNames(lang);
    private final Component rarity = Component.text("Legendario", NamedTextColor.GOLD);
    private final EliteDefinition vampiric = EliteParserTest.elite("{id: vampiric, name: '&cVampírico'}");
    private final EliteDefinition volatil = EliteParserTest.elite("{id: volatile, name: '&6Explosivo'}");

    EliteNamesTest() {
        when(lang.raw(anyString())).thenAnswer(call -> call.getArgument(0));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** La barra pone detrás un espacio y el nombre de la criatura. */
    @Test
    void theBarNamesThem() {
        assertEquals("Legendario · Vampírico · Explosivo ·", plain(names.prefix(rarity, List.of(vampiric, volatil))));
        assertEquals("Vampírico ·", plain(names.prefix(null, List.of(vampiric))));
    }

    @Test
    void theServersLanguageWins() {
        when(lang.raw("overhaul.elite.vampiric.name")).thenReturn("&cVampiric");
        assertEquals("Vampiric ·", plain(names.prefix(null, List.of(vampiric))));
    }

    @Test
    void withoutElitesTheBarIsTheSame() {
        assertSame(rarity, names.prefix(rarity, List.of()));
        assertNull(names.prefix(null, List.of()));
    }

}
