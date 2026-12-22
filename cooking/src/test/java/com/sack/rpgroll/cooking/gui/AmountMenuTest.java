package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

class AmountMenuTest {

    /** Dos trigos por tanda. */
    @ParameterizedTest
    @CsvSource({AmountMenu.MAX + ",14,7", AmountMenu.MAX + ",64,16", AmountMenu.ONE + ",64,1", AmountMenu.FOUR + ",64,4",
            AmountMenu.SIXTEEN + ",64,16", AmountMenu.SIXTEEN + ",10,5"})
    void ordersWhatFits(int button, int wheat, int batches) {
        Screen s = new Screen(Live.stack(own("mc:wheat"), wheat));
        Station mill = s.openStation(StationKind.MILL);
        s.click(s.slotOf("flour"));
        s.click(button);
        int queued = mill.state().queue().stream().mapToInt(o -> o.batches().size()).sum();
        assertEquals(batches, queued + (mill.state().running() == null ? 0 : 1));
        assertInstanceOf(StationMenu.class, s.current());
    }

    @Test
    void tellsWhyNot() {
        Screen s = new Screen(Live.stack(own("onion"), 9));
        s.openStation(StationKind.BOARD);
        s.click(s.slotOf("chopped_onion"));
        s.click(AmountMenu.ONE);
        verify(s.lang).send(any(), eq("station.needs_utensil"), any(), any());
        s.click(AmountMenu.BACK);
        assertInstanceOf(StationMenu.class, s.current());
    }
}
