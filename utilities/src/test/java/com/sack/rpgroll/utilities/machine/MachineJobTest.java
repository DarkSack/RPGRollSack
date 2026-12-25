package com.sack.rpgroll.utilities.machine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MachineJobTest {
    @Test void roundTrip() {
        MachineJob j = new MachineJob("crusher/raw_iron", 4, 100, 80, 37);
        assertEquals(j, MachineJob.decode(j.encode()));
    }

    @Test void corruptJobIsIgnored() {
        for (String bad : List.of("", "x", "a|b|c|d|e", "a/b|1|100|20", "a/b|1|100|20|5|6", "a/b|0|100|20|5", "a/b|257|100|20|5",
                "a/b|-1|100|20|5", "a/b|1|0|20|0", "a/b|1|-5|20|0", "a/b|1|100|-20|5", "a/b|1|100|20|-5", "a/b|1|100|20|101",
                "|1|100|20|5", "a/b|1|99999999999|20|5")) {
            assertNull(MachineJob.decode(bad), bad);
        }
        assertNull(MachineJob.decode(null));
    }
}
