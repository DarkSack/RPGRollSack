package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class LinkTypeTest {
    @Test void aSecondOfEnergyFitsInEachEnd() {
        assertEquals(new EnergySpec(10_000, 500, 500, EnergyRole.CABLE, 0), BRIDGE.energy());
        assertEquals(new EnergySpec(200_000, 10_000, 10_000, EnergyRole.CABLE, 0), SENDER.energy());
        assertEquals(SENDER.energy(), RECEIVER.energy());
        assertEquals(new EnergySpec(1_000_000, 50_000, 50_000, EnergyRole.CABLE, 0), PORTAL.energy());
    }

    @Test void theyAreTakenAwayWithWhatWasChosen() {
        for (DeviceType t : List.of(BRIDGE, SENDER, RECEIVER, PORTAL)) {
            assertFalse(t.plainDrop());
            assertEquals(LimitGroup.TRANSPORT, t.limitGroup());
        }
        assertTrue(SIGNAL.plainDrop());
        assertEquals(LimitGroup.CABLE, SIGNAL.limitGroup());
    }

    @Test void whoSendsAndWhoReceives() {
        Device s = device(SENDER, 0, 0, 0);
        Device r = device(RECEIVER, 0, 0, 0);
        Device both = device(PORTAL, 0, 0, 0);
        assertEquals(List.of(true, false, false, true), List.of(SENDER.sends(s), SENDER.receives(s), RECEIVER.sends(r), RECEIVER.receives(r)));
        assertEquals(List.of(true, false), List.of(PORTAL.sends(both), PORTAL.receives(both)));
        LinkType.flip(both);
        assertEquals(List.of(false, true), List.of(PORTAL.sends(both), PORTAL.receives(both)));
        LinkType.flip(both);
        assertTrue(PORTAL.sends(both));
        LinkType.flip(s);                                // no tiene modo
        assertTrue(SENDER.sends(s));
        assertEquals(List.of(false, true), List.of(SENDER.dimensional(), PORTAL.dimensional()));
    }

    @Test void eachButtonIsItsOwn() {
        Device d = device(BRIDGE, 0, 0, 0);
        for (Carry c : Carry.values()) assertTrue(Crossing.carries(d, c));
        Crossing.toggle(d, Carry.FLUID);
        Crossing.toggle(d, Carry.ENERGY);
        assertEquals(List.of(true, false, true, false), List.of(Carry.values()).stream().map(c -> Crossing.carries(d, c)).toList());
        Crossing.toggle(d, Carry.FLUID);
        assertTrue(Crossing.carries(d, Carry.FLUID));
        assertFalse(Crossing.carries(d, Carry.ENERGY));
    }

    @Test void itLightsUpWhileItWorks() {
        boolean[] works = {true};
        BridgeType t = new BridgeType(TestBlocks.def("b", "{type: bridge, tier: 2}"), EnergyConfig.DEFAULTS, () -> BlockLook.of("b"), d -> works[0]);
        Device d = device(t, 0, 0, 0);
        t.tick(d, 10);
        assertEquals(DeviceState.ON, d.state());
        works[0] = false;
        t.tick(d, 10);
        assertEquals(DeviceState.OFF, d.state());
        assertEquals("rpgroll_utilities:b_on", t.model(DeviceState.ON));
    }
}
