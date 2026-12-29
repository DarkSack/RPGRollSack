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

    private static ItemStack stack(int amount) {
        ItemStack stack = mock(ItemStack.class);
        int[] now = {amount};
        when(stack.getAmount()).thenAnswer(i -> now[0]);
        doAnswer(i -> now[0] = i.getArgument(0)).when(stack).setAmount(anyInt());
        when(stack.getType()).thenReturn(org.bukkit.Material.TRIAL_KEY);
        when(stack.clone()).thenAnswer(i -> stack(now[0]));
        return stack;
    }

    /** Lo de otros módulos, como un tomate con su calidad, se deja entero; lo que no cabe sigue con el trabajador. */
    @Test
    void customItemsAreDepositedToo() {
        worker.carriedItems().clear();
        worker.addCarried(stack(5));
        assertEquals(5, worker.carriedTotal());
        ItemStack two = stack(2);
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>(Map.of(0, two)));
        logistics.deposit(worker, warehouse, null);
        assertEquals(2, worker.carriedTotal());
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());
        logistics.deposit(worker, new Warehouse(warehouse.location(), "wheat"), null);
        assertEquals(2, worker.carriedTotal(), "el filtro del almacén no lo admite");
        when(charge.getAsBoolean()).thenReturn(false, true);
        logistics.deposit(worker, warehouse, charge);
        assertEquals(2, worker.carriedTotal(), "sin pagar, sigue con él");
        logistics.deposit(worker, warehouse, charge);
        assertEquals(0, worker.carriedTotal());
    }
}
