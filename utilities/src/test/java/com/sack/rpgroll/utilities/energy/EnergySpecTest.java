package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EnergySpecTest {
    private static final EnergySpec SPEC = new EnergySpec(1000, 10, 10, EnergyRole.STORAGE, 0);

    private final Map<String, String> data = new HashMap<>();
    private final DeviceView view = mock(DeviceView.class);

    EnergySpecTest() {
        DeviceType type = mock(DeviceType.class);
        when(type.energy()).thenReturn(SPEC);
        when(view.type()).thenReturn(type);
        when(view.data("energy")).thenAnswer(i -> data.get("energy"));
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(1))).when(view).data(anyString(), anyString());
    }

    @Test void specRejectsNegativeValues() {
        assertThrows(IllegalArgumentException.class, () -> new EnergySpec(-1, 0, 0, EnergyRole.STORAGE, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnergySpec(0, -1, 0, EnergyRole.STORAGE, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnergySpec(0, 0, -1, EnergyRole.STORAGE, 0));
        assertThrows(IllegalArgumentException.class, () -> new EnergySpec(0, 0, 0, EnergyRole.STORAGE, -1));
        assertDoesNotThrow(() -> new EnergySpec(0, 0, 0, EnergyRole.CABLE, 0));
    }

    @Test void storedReadsZeroWhenMissingOrCorrupt() {
        assertEquals(0, EnergySpec.stored(view));
        data.put("energy", "abc");
        assertEquals(0, EnergySpec.stored(view));
        data.put("energy", "-5");
        assertEquals(0, EnergySpec.stored(view));
        data.put("energy", "42");
        assertEquals(42, EnergySpec.stored(view));
    }

    @Test void setStoredClampsAndSkipsUnchanged() {
        EnergySpec.setStored(view, 5000);
        assertEquals("1000", data.get("energy"));
        EnergySpec.setStored(view, -3);
        assertEquals("0", data.get("energy"));
        clearInvocations(view);
        EnergySpec.setStored(view, 0);
        verify(view, never()).data(anyString(), anyString());
        EnergySpec.setStored(view, 7);
        EnergySpec.setStored(view, 7);
        verify(view, times(1)).data("energy", "7");
    }

    @Test void defaultEnergyRoleComesFromSpec() {
        DeviceType t = new DeviceType() {
            public String id() { return "x"; }
            public int tier() { return 1; }
            public org.bukkit.Material carrier() { return null; }
            public EnergySpec energy() { return SPEC; }
        };
        assertEquals(EnergyRole.STORAGE, t.energyRole(view));
    }
}
