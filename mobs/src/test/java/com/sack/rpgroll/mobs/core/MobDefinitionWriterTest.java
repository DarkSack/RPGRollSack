package com.sack.rpgroll.mobs.core;

import com.sack.rpgroll.mobs.gui.editor.MobEditorSession;
import com.sack.rpgroll.mobs.gui.editor.PhaseEditGUI;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** El editor en juego reescribe el archivo entero: lo que no sepa guardar, se pierde. */
class MobDefinitionWriterTest {

    private static final String BOSS = """
            id: boss
            base-entity-type: HUSK
            ai: {melee-cooldown: 1500ms}
            skills: [{id: s, cooldown: 2500ms}]
            attacks:
              every: 4500ms
              list:
                slam:
                  weight: 12
                  cooldown: 8s
                  range: 0-7
                  shape: RING
                  at: TARGET
                  size: 5
                  inner: 1.5
                  warn: 1.2s
                  particle: FLAME
                  sound: a.b
                  animation: slam
                  start: [{type: SOUND, sound: A}]
                  hit: [{type: DAMAGE, amount: 9}]
                  end: [{type: PARTICLE, particle: CRIT}]
                plain: {shape: CIRCLE}
            phases:
              - id: one
                health-threshold-percent: 100
              - id: two
                health-threshold-percent: 50
                invulnerable: 2s
                dialogue: "¡No!"
                attacks: {every: 2.5s, slam: 20, plain: 0}
            """;

    @TempDir
    File folder;

    private static MobDefinition parse(YamlConfiguration config) {
        return new MobParser().parse(config);
    }

    private MobDefinition saved(MobDefinition definition) throws Exception {
        File file = new File(folder, "boss.yml");
        new MobDefinitionWriter().save(definition, file, "es");
        return parse(YamlConfiguration.loadConfiguration(file));
    }

    private static MobDefinition boss() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(BOSS);
        return parse(config);
    }

    @Test
    void phasesReadTheirAttacks() throws Exception {
        MobPhase two = boss().phases().get(1);
        assertEquals(2500L, two.attackEveryMillis());
        assertEquals(Map.of("slam", 20.0, "plain", 0.0), two.attackWeights());
        assertEquals(2000, two.invulnerableMillis());
        assertEquals(null, boss().phases().getFirst().attackEveryMillis());
    }

    @Test
    void attacksSurviveASave() throws Exception {
        MobDefinition boss = boss();
        MobDefinition after = saved(boss);
        assertEquals(2, after.attacks().list().size());
        assertEquals(boss.attacks(), after.attacks());
        assertEquals(boss.phases(), after.phases());
        assertEquals(1500, after.ai().meleeCooldownMillis());
        assertEquals(2500, after.skills().getFirst().cooldownMillis());
    }

    @Test
    void attacksSurviveTheEditor() throws Exception {
        MobDefinition boss = boss();
        MobDefinition after = saved(new MobEditorSession(boss, null, null, null, null).buildDefinition());
        assertEquals(boss.attacks(), after.attacks());
        assertEquals(boss.phases(), after.phases());
    }

    @Test
    void editingAPhaseKeepsItsAttacks() throws Exception {
        MobPhase two = boss().phases().get(1);
        for (MobPhase edited : List.of(PhaseEditGUI.withId(two, "x"), PhaseEditGUI.withThreshold(two, 10),
                PhaseEditGUI.withMultipliers(two, Map.of()), PhaseEditGUI.withSkills(two, List.of()),
                PhaseEditGUI.withBossBarColor(two, "RED"), PhaseEditGUI.withBossBarTitle(two, "x"),
                PhaseEditGUI.withDialogue(two, "x"), PhaseEditGUI.withParticle(two, "x"))) {
            assertEquals(two.attackEveryMillis(), edited.attackEveryMillis());
            assertEquals(two.attackWeights(), edited.attackWeights());
            assertEquals(two.invulnerableMillis(), edited.invulnerableMillis());
        }
    }

}
