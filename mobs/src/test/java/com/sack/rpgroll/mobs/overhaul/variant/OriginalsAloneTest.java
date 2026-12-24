package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.entity.Chicken;
import org.bukkit.entity.Husk;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Spider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Un jefe de base husk nacía a veces cría y montado en un pollo: ni andaba ni pensaba. */
class OriginalsAloneTest {

    @Test
    void bornAdultAndOnFootWithoutItsMount() {
        Husk boss = mock(Husk.class);
        Chicken mount = mock(Chicken.class);
        when(mount.getTicksLived()).thenReturn(0);
        when(boss.getVehicle()).thenReturn(mount);
        Originals.alone(boss);
        verify(boss).setAdult();
        verify(boss).leaveVehicle();
        verify(mount).remove();
    }

    @Test
    void aChickenThatWasAlreadyThereStays() {
        Husk boss = mock(Husk.class);
        Chicken mount = mock(Chicken.class);
        when(mount.getTicksLived()).thenReturn(900);
        when(boss.getVehicle()).thenReturn(mount);
        Originals.alone(boss);
        verify(boss).leaveVehicle();
        verify(mount, never()).remove();
    }

    @Test
    void nobodyRidesIt() {
        Spider spider = mock(Spider.class);
        Skeleton rider = mock(Skeleton.class);
        when(spider.getPassengers()).thenReturn(List.of(rider));
        Originals.alone(spider);
        verify(spider).eject();
        verify(rider).remove();
    }

}
