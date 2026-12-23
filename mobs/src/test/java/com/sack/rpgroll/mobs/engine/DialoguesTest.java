package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobDialogueLine;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.core.MobTrigger;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code dialogues} se leía y se editaba, pero nadie lo decía. */
class DialoguesTest {

    private static final MobDefinition BOSS = new MobDefinition("boss", null, null, null, 1, null, null, null,
            MobModel.defaults("HUSK"), null, null, null, null, null, null, null, null, null,
            List.of(new MobDialogueLine(MobTrigger.SPAWN, null, "hola"),
                    new MobDialogueLine(MobTrigger.DEATH, null, "adiós"),
                    new MobDialogueLine(MobTrigger.PHASE_CHANGE, "two", "la dos"),
                    new MobDialogueLine(MobTrigger.PHASE_CHANGE, null, "otra")), null, null);

    private static MobPhase phase(String id, String dialogue) {
        return new MobPhase(id, 50, null, null, null, null, dialogue, null);
    }

    @Test
    void saysSpawnAndDeath() {
        assertEquals(List.of("hola"), Dialogues.lines(BOSS, MobTrigger.SPAWN));
        assertEquals(List.of("adiós"), Dialogues.lines(BOSS, MobTrigger.DEATH));
        assertEquals(List.of(), Dialogues.lines(BOSS, MobTrigger.ATTACK));
    }

    @Test
    void phaseLineWinsOverTheTrigger() {
        assertEquals(List.of("la dos"), Dialogues.lines(BOSS, phase("two", null)));
        assertEquals(List.of("otra"), Dialogues.lines(BOSS, phase("three", null)));
    }

    @Test
    void onlyOneLinePerPhase() {
        assertEquals(List.of("¡No!"), Dialogues.lines(BOSS, phase("two", "¡No!")));
    }

}
