package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobDialogueLine;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.core.MobTrigger;

import java.util.List;

/** Qué frases valen en cada momento; con varias, se dice una al azar. */
final class Dialogues {

    private Dialogues() {
    }

    static List<String> lines(MobDefinition definition, MobTrigger trigger) {
        return definition.dialogues().stream()
                .filter(line -> line.trigger() == trigger && line.phaseId() == null)
                .map(MobDialogueLine::text).toList();
    }

    /** La de la propia fase; si no, la escrita para ella; si no, la de cualquier cambio de fase. */
    static List<String> lines(MobDefinition definition, MobPhase phase) {

        if (phase.dialogueLine() != null) {
            return List.of(phase.dialogueLine());
        }
        List<String> own = definition.dialogues().stream().filter(line -> phase.id().equals(line.phaseId()))
                .map(MobDialogueLine::text).toList();
        return own.isEmpty() ? lines(definition, MobTrigger.PHASE_CHANGE) : own;
    }

}
