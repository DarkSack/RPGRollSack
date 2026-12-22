package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.seasons.api.SeasonsAPI;
import com.sack.rpgroll.seasons.core.Season;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class SeasonsLinkTest {

    final World world = mock(World.class); // Location solo la guarda con una referencia débil
    final Location here = new Location(world, 0, 0, 0);

    @Test
    void theSeasonThereOrNothing() {
        SeasonsAPI api = mock(SeasonsAPI.class);
        Season winter = mock(Season.class);
        when(winter.id()).thenReturn("Winter");
        try (var ready = mockStatic(SeasonsAPI.class)) {
            assertEquals(Optional.empty(), SeasonsLink.season(here)); // aún no está listo
            ready.when(SeasonsAPI::isReady).thenReturn(true);
            ready.when(SeasonsAPI::get).thenReturn(api);
            when(api.getCurrentSeason(here)).thenReturn(Optional.of(winter));
            assertEquals(Optional.of("winter"), SeasonsLink.season(here));
            assertEquals(Optional.empty(), SeasonsLink.season(null));
            when(api.getCurrentSeason(here)).thenThrow(new IllegalStateException("recargando"));
            assertEquals(Optional.empty(), SeasonsLink.season(here));
        }
    }
}
