package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.engine.TargetPicker.Aim;
import com.sack.rpgroll.combat.engine.TargetPicker.Candidate;
import org.junit.jupiter.api.Test;

import java.util.List;

class TargetPickerTest {

    private static Candidate<String> aimed(String name, double distance) {
        return new Candidate<>(name, Aim.DIRECT, false, distance, 0);
    }

    private static Candidate<String> hostile(String name, double distance, double angle) {
        return new Candidate<>(name, Aim.NONE, true, distance, angle);
    }

    private static Candidate<String> peaceful(String name, double distance, double angle) {
        return new Candidate<>(name, Aim.NONE, false, distance, angle);
    }

    @Test
    void theOneUnderTheCrosshairIsFirstEvenIfItIsPeacefulOrFarther() {
        assertEquals(List.of("vaca", "zombi"), TargetPicker.pick(
                List.of(hostile("zombi", 1, 20), aimed("vaca", 3)), true, 5));
    }

    @Test
    void ofTwoUnderTheCrosshairTheNearestIsTheMainOneAndTheOtherPeacefulIsSpared() {
        assertEquals(List.of("cerca"), TargetPicker.pick(List.of(aimed("lejos", 3), aimed("cerca", 1)), true, 5));
    }

    /** Pegado al Gólem cristalino y apuntando a un cristal: la mira solo roza el margen del cuerpo. */
    @Test
    void whatTheCrosshairReallyTouchesBeatsANearerOneItOnlyGrazes() {
        var golem = new Candidate<>("gólem", Aim.GRAZED, true, 0.8, 40);
        assertEquals(List.of("cristal", "gólem"), TargetPicker.pick(List.of(golem, aimed("cristal", 2.6)), true, 5));
        assertEquals(List.of("gólem", "zombi"), TargetPicker.pick(List.of(golem, hostile("zombi", 2, 5)), true, 5));
    }

    @Test
    void peacefulBystandersAreSparedUnlessConfigured() {
        var all = List.of(peaceful("aldeano", 1, 5), hostile("zombi", 2, 30));
        assertEquals(List.of("zombi"), TargetPicker.pick(all, true, 5));
        assertEquals(List.of("aldeano", "zombi"), TargetPicker.pick(all, false, 5));
    }

    @Test
    void withoutAnAimedOneTheClosestToTheCrosshairLeadsAndTheRestGoByDistance() {
        assertEquals(List.of("centro", "cerca", "lejos"), TargetPicker.pick(List.of(
                hostile("lejos", 3, 40), hostile("cerca", 1, 50), hostile("centro", 2.5, 10)), true, 5));
    }

    @Test
    void theCapKeepsTheMainTarget() {
        assertEquals(List.of("b"), TargetPicker.pick(List.of(hostile("a", 1, 50), hostile("b", 3, 5)), true, 1));
    }
}
