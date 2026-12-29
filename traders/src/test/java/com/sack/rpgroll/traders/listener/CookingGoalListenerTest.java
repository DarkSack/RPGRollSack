package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.cooking.api.CookingAPI;
import com.sack.rpgroll.cooking.event.CropHarvestedEvent;
import com.sack.rpgroll.cooking.event.DishCookedEvent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class CookingGoalListenerTest {

    private final Player ana = mock(Player.class);
    private final List<String> progress = new ArrayList<>();
    private final CookingGoalListener listener = new CookingGoalListener((player, type, params, amount) ->
            progress.add(type + " " + params + " " + amount));

    private void cook(Player by) {
        ItemStack soup = com.sack.rpgroll.traders.fakes.Stacks.plain(Material.BEETROOT_SOUP, 2);
        DishCookedEvent event = mock(DishCookedEvent.class);
        when(event.getPlayer()).thenReturn(by);
        when(event.getResult()).thenReturn(soup);
        try (MockedStatic<CookingAPI> api = mockStatic(CookingAPI.class)) {
            api.when(() -> CookingAPI.id(any())).thenReturn(Optional.of("tomato_soup"));
            listener.onCooked(event);
        }
    }

    @Test
    void everyDishOfTheBatchCounts() {
        cook(ana);
        assertEquals(List.of("COOK_ITEM {item=rpgcooking:tomato_soup} 2"), progress);
    }

    @Test
    void theCookLeft() {
        cook(null);
        assertEquals(List.of(), progress);
    }

    @Test
    void onePlantIsOneHarvest() {
        listener.onHarvested(new CropHarvestedEvent(ana, mock(Block.class), "tomato", List.of()));
        assertEquals(List.of("HARVEST_CROP {crop=rpgcooking:tomato} 1"), progress);
    }
}
