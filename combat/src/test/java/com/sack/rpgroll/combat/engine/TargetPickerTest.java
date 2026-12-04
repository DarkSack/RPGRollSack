package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.engine.TargetPicker.Candidate;
import org.junit.jupiter.api.Test;

import java.util.List;

class TargetPickerTest {

    private static Candidate<String> aimed(String name, double distance) {
        return new Candidate<>(name, true, false, distance, 0);
    }

    private static Candidate<String> hostile(String name, double distance, double angle) {
        return new Candidate<>(name, false, true, distance, angle);
    }

    private static Candidate<String> peaceful(String name, double distance, double angle) {
        return new Candidate<>(name, false, false, distance, angle);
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
