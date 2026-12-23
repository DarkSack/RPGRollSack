package com.sack.rpgroll.seasons.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.seasons.core.ClimateProfile;
import com.sack.rpgroll.seasons.core.DurationUnit;
import com.sack.rpgroll.seasons.core.SeasonMobModifier;
import com.sack.rpgroll.seasons.core.SubSeason;
import com.sack.rpgroll.seasons.core.VegetationEffectType;
import com.sack.rpgroll.seasons.core.WorldEventComponent;
import com.sack.rpgroll.seasons.core.WorldEventComponentType;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** Lo que se escribe por chat en los editores. */
class ChatFormatsTest {

    @Test
    void idsAreFileNames() {
        assertEquals("primavera_del_año", ChatFormats.id(" Primavera del Año "));
        for (String bad : List.of("", "a/b", "..\\server", "_oculta", "a.b")) {
            invalid(bad, ChatFormats::id, bad);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "ninguno", "Ninguna", "none", "nenhum", "nenhuma" })
    void theWordForNothingWorksInEveryLanguage(String word) {
        assertNull(ChatFormats.optional(word));
    }

    @Test
    void anOptionalValueKeepsItsCase() {
        assertEquals("Winter_Yeti", ChatFormats.optional(" Winter_Yeti "));
    }

    /** «taiga -5» se tomaba por un mapa vacío y borraba los modificadores que había. */
    @Test
    void numbersNeedTheirEquals() {
        assertEquals(Map.of("taiga", -10.0, "desert", 5.5), ChatFormats.numbers("Taiga=-10, desert=5.5"));
        assertEquals(Map.of(), ChatFormats.numbers(""));
        invalid("taiga=1, desert 5", ChatFormats::numbers, "desert 5");
        invalid("taiga=frío", ChatFormats::numbers, "frío");
        invalid("taiga=NaN", ChatFormats::numbers, "NaN");
    }

    @Test
    void theClimateChangesOnlyWhatIsWritten() {
        ClimateProfile old = ClimateProfile.temperate();
        ClimateProfile snowy = ChatFormats.climate(old, "snow-chance=0.5, base-temperature=-5");
        assertEquals(0.5, snowy.snowChance());
        assertEquals(-5, snowy.baseTemperature());
        assertEquals(old.rainChance(), snowy.rainChance());
        invalid("lluvia=0.5", line -> ChatFormats.climate(old, line), "lluvia");
    }

    @Test
    void durations() {
        assertEquals(new ChatFormats.Duration(3, DurationUnit.REAL_DAYS), ChatFormats.duration("3 real_days"));
        invalid("tres REAL_DAYS", ChatFormats::duration, "tres");
        invalid("0 REAL_DAYS", ChatFormats::duration, "0");
        invalid("3 días", ChatFormats::duration, "días");
        invalid("3", ChatFormats::duration, "3");
    }

    /** Con un nombre de dos palabras, la segunda se tomaba por la cantidad. */
    @Test
    void aSubSeasonNameCanHaveSpaces() {
        assertEquals(new SubSeason("temprana", "Temprana", 2, DurationUnit.MINECRAFT_DAYS, null),
                ChatFormats.subSeason("temprana Temprana 2 MINECRAFT_DAYS"));
        assertEquals(new SubSeason("temprana", "Primavera temprana", 2, DurationUnit.MINECRAFT_DAYS, -3.5),
                ChatFormats.subSeason("temprana Primavera temprana 2 MINECRAFT_DAYS -3.5"));
        invalid("temprana 2 MINECRAFT_DAYS", ChatFormats::subSeason, "temprana 2 MINECRAFT_DAYS");
        invalid("temprana Temprana 2 días", ChatFormats::subSeason, "días");
    }

    @Test
    void mobChancesGoFromZeroToOne() {
        assertEquals(new SeasonMobModifier("winter_yeti", 0.05), ChatFormats.mobModifier("winter_yeti 0.05"));
        invalid("winter_yeti 5", ChatFormats::mobModifier, "5");
        invalid("winter_yeti", ChatFormats::mobModifier, "winter_yeti");
    }

    @Test
    void anUnknownVegetationIsAnError() {
        assertEquals(Set.of(VegetationEffectType.SNOW_LAYERS, VegetationEffectType.ICE_LAKES),
                ChatFormats.vegetation("snow_layers, ICE_LAKES"));
        assertEquals(Set.of(), ChatFormats.vegetation(""));
        invalid("SNOW_LAYERS, nieve", ChatFormats::vegetation, "nieve");
    }

    /** La coma de un mensaje partía el texto y lo de detrás se perdía. */
    @Test
    void aComponentTextCanHaveCommas() {
        assertEquals(new WorldEventComponent(WorldEventComponentType.MESSAGE, Map.of("text", "Cuidado, viene la nieve")),
                ChatFormats.component("message text=Cuidado, viene la nieve"));
        assertEquals(new WorldEventComponent(WorldEventComponentType.PARTICLE, Map.of("particle", "FLAME", "count", "30")),
                ChatFormats.component("PARTICLE particle=FLAME, count=30"));
        invalid("NIEVE count=1", ChatFormats::component, "NIEVE");
        invalid("PARTICLE FLAME", ChatFormats::component, "FLAME");
        invalid("SPAWN_MOB type=ZOMBIE", ChatFormats::component, "type=ZOMBIE");
    }

    @Test
    void onlyNamedColors() {
        assertEquals("AQUA", ChatFormats.color(" aqua "));
        invalid("celeste", ChatFormats::color, "celeste");
    }

    @Test
    void anErrorIsToldAndChangesNothing() {
        Player player = mock(Player.class);
        LangManager lang = mock(LangManager.class);
        List<Object> applied = new ArrayList<>();

        ChatFormats.read(player, lang, "celeste", ChatFormats::color, applied::add);
        assertEquals(List.of(), applied);
        verify(lang).send(player, "gui.common.invalid_value", "value", "celeste");

        ChatFormats.read(player, lang, "gold", ChatFormats::color, applied::add);
        assertEquals(List.of("GOLD"), applied);
    }

    /** En la placa del título caben unas 31 letras. */
    @ParameterizedTest
    @CsvSource({ "calendar_editor,calendars,id", "season_editor,seasons,display-name",
            "sub_seasons_editor,seasons,display-name", "mob_modifiers_editor,seasons,display-name",
            "world_event_editor,events,id", "world_event_components_editor,events,id", "region_editor,regions,id" })
    void theShippedNamesFitInTheEditorTitle(String menu, String folder, String field) throws IOException {
        Path resources = Path.of("src/main/resources");
        try (Stream<Path> files = Files.list(resources.resolve(folder))) {
            for (Path file : files.filter(file -> !file.getFileName().toString().startsWith("_")).toList()) {
                String name = ChatFormats.plain(YamlConfiguration.loadConfiguration(file.toFile()).getString(field));
                for (String lang : List.of("es", "en", "pt_BR")) {
                    String title = YamlConfiguration.loadConfiguration(resources.resolve("lang/" + lang + ".yml").toFile())
                            .getString("gui." + menu + ".title");
                    String shown = ChatFormats.plain(title.replace("{id}", name));
                    assertTrue(shown.length() <= 31, lang + ": " + shown);
                }
            }
        }
    }

    private static void invalid(String line, Function<String, ?> parser, String told) {
        assertEquals(told, assertThrows(IllegalArgumentException.class, () -> parser.apply(line)).getMessage());
    }
}
