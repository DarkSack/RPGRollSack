package com.sack.rpgroll.utilities.debug;

import com.sack.rpgroll.utilities.api.DeviceView;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class DebugBufferTypeTest {
    @Test void debugBufferAccumulatesElapsedTicks() {
        Map<String, String> data = new HashMap<>();
        DeviceView view = mock(DeviceView.class);
        when(view.data(anyString())).thenAnswer(i -> data.get(i.getArgument(0)));
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(1))).when(view).data(anyString(), anyString());
        var type = new DebugBufferType();

        type.tick(view, 25);
        type.tick(view, 25);

        assertEquals("50", data.get("ticks"));
        verify(view, times(2)).markDirty();
    }
}
