package com.sack.rpgroll.mobs.core;

import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.editor.MobEditorSession;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Guardar desde el editor no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources/mobs");

    private static final Set<String> GOALS = Set.of("ATTACK_PLAYERS", "FLEE", "PATROL", "GUARD_REGION", "DEFEND_ALLY",
            "FOLLOW_LEADER", "STAY_STILL");

    @TempDir
    Path mobs;

    @Test
    void savingKeepsEveryShippedMob() throws IOException {
        List<Path> shipped;
        try (Stream<Path> files = Files.walk(SHIPPED)) {
            shipped = files.filter(file -> file.toString().endsWith(".yml")).toList();
        }
        assertFalse(shipped.isEmpty());
        for (Path file : shipped) {
            MobDefinition mob = parse(file);
            // En otra carpeta y con otro nombre que los que diría la criatura.
            Path loaded = Files.createDirectories(mobs.resolve("otra/dentro")).resolve("x" + file.getFileName());
            YamlConfiguration translated = read(file);
            translated.set("translations.en.display-name", "In English");
            translated.save(loaded.toFile());

            assertEquals(loaded.toFile(), MobFiles.of(mobs.toFile(), mob.category(), mob.id()), file.toString());
            new MobDefinitionWriter().save(mob, loaded.toFile(), "es");

            assertEquals(mob, parse(loaded), file.toString());
            assertEquals("In English", read(loaded).getString("translations.en.display-name"), file.toString());

            // Y lo que trae es algo que el motor entiende: lo que no, lo ignora sin decir nada.
            if (mob.nameColor() != null) {
                ChatFormats.color(mob.nameColor());
            }
            mob.ai().patrolPoints().forEach(ChatFormats::point);
            mob.skills().forEach(skill -> ChatFormats.conditions(String.join(";", skill.conditions())));
            assertTrue(GOALS.containsAll(mob.ai().goals()), file + ": " + mob.ai().goals());
        }
    }

    @Test
    void inATranslatedServerTheEditGoesToItsLanguage() throws IOException {
        Path file = Files.writeString(mobs.resolve("a.yml"), """
                id: a
                base-entity-type: ZOMBIE
                display-name: Trol
                translations:
                  en:
                    display-name: Troll
                """);
        new MobDefinitionWriter().save(MobDefinition.fresh("a", "ZOMBIE"), file.toFile(), "en");
        assertEquals("Trol", read(file).getString("display-name"));
        assertEquals("a", read(file).getString("translations.en.display-name"));
    }

    @Test
    void aNewOneGoesToTheFolderOfItsCategory() throws IOException {
        Path target = mobs.resolve("world_boss/nueva.yml");
        assertEquals(target.toFile(), MobFiles.of(mobs.toFile(), MobCategory.WORLD_BOSS, "nueva"));
        MobDefinition mob = MobDefinition.fresh("nueva", "HUSK");
        new MobDefinitionWriter().save(mob, target.toFile(), "es");
        assertEquals(mob, parse(target));
    }

    /** El motor entiende los dos nombres, pero el editor solo pinta uno. */
    @Test
    void bothNamesOfAHandAreTheSameSlot() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                id: a
                base-entity-type: ZOMBIE
                model: {equipment: {MAIN_HAND: STONE_SWORD, OFF_HAND: SHIELD}}
                """);
        assertEquals(Map.of("HAND", "STONE_SWORD", "OFFHAND", "SHIELD"),
                new MobParser().parse(yaml).model().equipment());
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertTrue(MobFiles.isId("troll-2_b"));
        for (String id : List.of("", "../x", "_oculta", "a.b", "con espacio")) {
            assertFalse(MobFiles.isId(id), id);
        }
    }

    private static MobSkill skill(String id, double chance) {
        return new MobSkill(id, id, null, 0, chance, List.of(), List.of());
    }

    private static MobEditorSession session(MobDefinition definition) {
        return new MobEditorSession(definition, null, null, null, null);
    }

    /** Una fase guarda copia de sus habilidades: si no se cambia también, la fase sigue con la de antes. */
    @Test
    void editingASkillAlsoChangesItsCopyInThePhases() {
        MobEditorSession session = session(MobDefinition.fresh("a", "ZOMBIE"));
        session.skills = List.of(skill("s", 100), skill("t", 100));
        session.phases = List.of(new MobPhase("f", 50, Map.of(), List.of(skill("t", 100), skill("s", 100)), null, null,
                null, null));
        session.replaceSkill(0, skill("s", 20));
        assertEquals(List.of(skill("s", 20), skill("t", 100)), session.skills);
        assertEquals(List.of(skill("t", 100), skill("s", 20)), session.phases.getFirst().skills());
    }

    @Test
    void renamingAPhaseKeepsItsDialogues() {
        MobEditorSession session = session(MobDefinition.fresh("a", "ZOMBIE"));
        session.phases = List.of(new MobPhase("f", 50, Map.of(), List.of(), null, null, null, null));
        session.dialogues = List.of(new MobDialogueLine(null, "f", "¡No!"), new MobDialogueLine(null, null, "Hola"));
        session.renamePhase(0, "furia");
        assertEquals("furia", session.phases.getFirst().id());
        assertEquals("furia", session.dialogues.getFirst().phaseId());
        assertEquals(new MobDialogueLine(null, null, "Hola"), session.dialogues.getLast());
    }

    private static MobDefinition parse(Path file) {
        return new MobParser().parse(read(file));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
