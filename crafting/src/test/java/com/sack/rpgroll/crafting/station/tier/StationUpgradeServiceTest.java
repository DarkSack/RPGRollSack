package com.sack.rpgroll.crafting.station.tier;

import com.sack.rpgroll.crafting.ingredient.IngredientMatcher;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.station.CustomStation;
import com.sack.rpgroll.crafting.station.CustomStationManager;
import com.sack.rpgroll.crafting.station.runtime.StationRuntime;
import com.sack.rpgroll.crafting.station.runtime.StationRuntimeRegistry;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StationUpgradeServiceTest {

    @Test
    void duplicateCostsRequireSeparateUnitsBeforeUpgrading() {
        Player player = mock(Player.class);
        PlayerInventory materials = mock(PlayerInventory.class);
        ItemStack iron = mock(ItemStack.class);
        when(iron.getType()).thenReturn(Material.IRON_INGOT);
        when(iron.getAmount()).thenReturn(1);
        when(materials.getContents()).thenReturn(new ItemStack[]{iron});
        when(player.getInventory()).thenReturn(materials);

        InventoryView view = mock(InventoryView.class);
        Inventory top = mock(Inventory.class);
        when(view.getTopInventory()).thenReturn(top);
        when(player.getOpenInventory()).thenReturn(view);
        StationRuntimeRegistry registry = mock(StationRuntimeRegistry.class);
        StationRuntime runtime = mock(StationRuntime.class);
        when(registry.findByInventory(top)).thenReturn(Optional.of(runtime));
        when(runtime.tier()).thenReturn(1);
        when(runtime.stationDefId()).thenReturn("forge");

        CustomStationManager stations = mock(CustomStationManager.class);
        CustomStation station = mock(CustomStation.class);
        when(stations.get("forge")).thenReturn(Optional.of(station));
        when(station.maxTier()).thenReturn(2);
        IngredientSpec cost = IngredientSpec.material("IRON_INGOT", 1);
        when(station.nextTierUpgrade(1)).thenReturn(Optional.of(new TierUpgrade(2, List.of(cost, cost), 0, null)));

        StationUpgradeService service = new StationUpgradeService(stations, registry, new IngredientMatcher(null));
        assertEquals(StationUpgradeService.Result.MISSING_COST, service.attemptUpgrade(player));
        org.mockito.Mockito.verify(materials, org.mockito.Mockito.never()).setItem(0, null);
        org.mockito.Mockito.verify(runtime, org.mockito.Mockito.never()).setTier(2);
    }
}
