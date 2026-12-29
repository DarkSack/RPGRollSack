package com.sack.rpgroll.common.crop;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CropAdapterTest {

    private final Block block = mock(Block.class);
    private final Player owner = mock(Player.class);
    private final List<ItemStack> crop = List.of(mock(ItemStack.class));
    private final CropAdapter none = mock(CropAdapter.class);
    private final CropAdapter tomatoes = mock(CropAdapter.class);

    private <T> T with(Supplier<T> action, CropAdapter... sources) {
        when(none.at(any())).thenReturn(Optional.empty());
        when(tomatoes.at(block)).thenReturn(Optional.of(new CropAdapter.State("tomato", true)));
        when(tomatoes.harvest(block, owner)).thenReturn(crop);
        Plugin plugin = mock(Plugin.class);
        ServicesManager services = mock(ServicesManager.class);
        when(services.getRegistrations(CropAdapter.class)).thenReturn(Arrays.stream(sources)
                .map(s -> new RegisteredServiceProvider<>(CropAdapter.class, s, ServicePriority.Normal, plugin)).toList());
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServicesManager).thenReturn(services);
            bukkit.when(Bukkit::getLogger).thenReturn(quiet);
            return action.get();
        }
    }

    @Test
    void onlyTheOneThatHasItHarvests() {
        assertEquals("tomato", with(() -> CropAdapter.find(block), none, tomatoes).orElseThrow().id());
        assertEquals(crop, with(() -> CropAdapter.reap(block, owner), none, tomatoes));
        verify(none, never()).harvest(any(), any());
    }

    @Test
    void nobodyHasIt() {
        assertEquals(Optional.empty(), with(() -> CropAdapter.find(block), none));
        assertEquals(List.of(), with(() -> CropAdapter.reap(block, owner)));
    }

    @Test
    void oneThatFailsIsSkipped() {
        CropAdapter broken = mock(CropAdapter.class);
        when(broken.at(any())).thenThrow(new IllegalStateException("roto"));
        assertEquals(crop, with(() -> CropAdapter.reap(block, owner), broken, tomatoes));
    }
}
