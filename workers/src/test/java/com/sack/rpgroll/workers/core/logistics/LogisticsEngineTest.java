package com.sack.rpgroll.workers.core.logistics;

import com.sack.rpgroll.workers.core.worker.PersonalityTrait;
import com.sack.rpgroll.workers.core.worker.Worker;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class LogisticsEngineTest {

    private final Worker worker = new Worker(UUID.randomUUID(), "miner", PersonalityTrait.RESPONSIBLE);
    private final LogisticsEngine logistics = new LogisticsEngine();
    private final Inventory inventory = mock(Inventory.class);
    private final Warehouse warehouse = new Warehouse(mock(Location.class), "");
    private final BooleanSupplier charge = mock(BooleanSupplier.class);

    @BeforeEach
    void setUp() {
        Block block = mock(Block.class);
        Container container = mock(Container.class);
        when(warehouse.location().getBlock()).thenReturn(block);
        when(block.getState()).thenReturn(container);
        when(container.getInventory()).thenReturn(inventory);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[1]);
        worker.carriedItems().put("STONE", 10);
    }

    @Test
    void repeatedTicksAtAFullWarehouseDoNotCharge() {
        ItemStack leftover = mock(ItemStack.class);
        when(leftover.getAmount()).thenReturn(10);
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>(Map.of(0, leftover)));

        try (var ignored = mockConstruction(ItemStack.class)) {
            logistics.deposit(worker, warehouse, charge);
            logistics.deposit(worker, warehouse, charge);
        }

        verifyNoInteractions(charge);
        assertEquals(Map.of("STONE", 10), worker.carriedItems());
    }

    @Test
    void aPartialDepositChargesOnceAndKeepsTheRemainder() {
        ItemStack leftover = mock(ItemStack.class);
        when(leftover.getAmount()).thenReturn(4);
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>(Map.of(0, leftover)));
        when(charge.getAsBoolean()).thenReturn(true);

        try (var ignored = mockConstruction(ItemStack.class)) {
            logistics.deposit(worker, warehouse, charge);
        }

        verify(charge).getAsBoolean();
        verify(inventory, never()).setStorageContents(any(ItemStack[].class));
        assertEquals(Map.of("STONE", 4), worker.carriedItems());
    }

    @Test
    void aFailedChargeRestoresStorageAndKeepsTheCargoForTheNextAttempt() {
        ItemStack original = mock(ItemStack.class);
        ItemStack snapshot = mock(ItemStack.class);
        when(original.clone()).thenReturn(snapshot);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[]{original});
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());
        when(charge.getAsBoolean()).thenReturn(false, true);

        try (var ignored = mockConstruction(ItemStack.class)) {
            logistics.deposit(worker, warehouse, charge);
            assertEquals(Map.of("STONE", 10), worker.carriedItems());

            logistics.deposit(worker, warehouse, charge);
            assertEquals(Map.of(), worker.carriedItems());
        }

        verify(charge, times(2)).getAsBoolean();
        verify(inventory).setStorageContents(new ItemStack[]{snapshot});
    }
}
