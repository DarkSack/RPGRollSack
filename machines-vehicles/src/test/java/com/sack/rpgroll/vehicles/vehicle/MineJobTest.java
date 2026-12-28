package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.Fan;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MineJobTest {
    @Test void itSurvivesBeingSaved() {
        MineJob j = new MineJob(new Fan(-1.5, 3, -90, 16, 3, 2), -12.94, 1, true);
        assertEquals(j, MineJob.of(j.text()));
        assertNull(MineJob.of(null));
        assertNull(MineJob.of("cualquier cosa"));
    }

    @Test void itEndsAfterTheLastLane() {
        MineJob j = new MineJob(new Fan(0, 0, 0, 16, 3, 2), 64, 1, true);
        assertFalse(j.next().done());
        assertTrue(j.next().next().done());
    }
}
