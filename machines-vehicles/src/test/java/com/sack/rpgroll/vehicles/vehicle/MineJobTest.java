package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.Fan;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MineJobTest {
    @Test void itSurvivesBeingSaved() {
        MineJob j = new MineJob(new Fan(-1.5, 3, -90, 16, 3, 2), -12.94, 1, 5, true);
        assertEquals(j, MineJob.of(j.text()));
        assertEquals(new MineJob(new Fan(-1.5, 3, -90, 16, 3, 2), -12.94, 1, 0, true), MineJob.of("-1.5,-12.94,3.0,-90.0,16,3,2,1,true")); // los guardados antes de haber hoyos
        assertNull(MineJob.of(null));
        assertNull(MineJob.of("cualquier cosa"));
    }

    @Test void itEndsAfterTheLastLane() {
        MineJob j = new MineJob(new Fan(0, 0, 0, 16, 3, 2), 64, 1, 0, true);
        assertFalse(j.at(2).done());
        assertTrue(j.at(3).done());
        MineJob pit = new MineJob(new Fan(0, 0, 0, 16, 3, 8), 64, 3, 5, true);
        assertFalse(pit.done());
        assertTrue(pit.at(5).done());
    }
}
