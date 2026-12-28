package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.GameMode;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ChestUpgradeTest extends StoreFixture {
    private final DeviceService devices = mock(DeviceService.class);
    private final UtilitiesItems items = mock(UtilitiesItems.class);
    private final UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
    private final PlayerSaves saves = new PlayerSaves(() -> { }, mock(AuditLog.class), stacks::kind);
    private final ChestUpgrade upgrade = new ChestUpgrade(devices, items, registry, saves, mock(AuditLog.class));
    private final ChestType iron = chest("chest_iron", 90);
    private final ChestType gold = chest("chest_gold", 135);
    private final Device placed = drawer(null, iron);
    private final CompletableFuture<Void> base = new CompletableFuture<>();

    private ChestType chest(String id, int slots) {
        ChestType t = new ChestType(TestBlocks.def(id, "{type: chest, tier: 1, slots: " + slots + "}"), () -> BlockLook.of(id), stacks, touched::add);
        when(registry.get(id)).thenReturn(Optional.of(t));
        when(items.create(eq(t), anyInt())).thenAnswer(i -> stacks.of(id, i.getArgument(1)));
        return t;
    }

    private Device drawer(Void nothing, ChestType t) {
        return new Device(UUID.randomUUID(), t, new com.sack.rpgroll.utilities.device.BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                com.sack.rpgroll.utilities.api.DeviceState.OFF, new java.util.HashMap<>(), new com.sack.rpgroll.utilities.device.DeviceInventory(90, stacks));
    }

    @BeforeEach void hand() {
        stacks.setup = (k, s) -> {
            when(s.isEmpty()).thenAnswer(i -> s.getAmount() <= 0);
            when(s.asQuantity(anyInt())).thenAnswer(i -> stacks.of(k, i.getArgument(0)));
        };
        when(items.idOf(any())).thenAnswer(i -> Optional.ofNullable(stacks.kind(i.getArgument(0))));
        when(items.boundId(any())).thenReturn(Optional.empty());
        when(player.isOnline()).thenReturn(true);
        when(player.getInventory().addItem(any(ItemStack[].class))).thenAnswer(i -> {
            mine[20] = i.getArgument(0);
            return new java.util.HashMap<>();
        });
        when(devices.ready(placed)).thenReturn(true);
        when(devices.retype(placed, gold)).thenReturn(base);
        mine[0] = of("chest_gold", 1);
    }

    @Test void onlyABetterAndEmptyOneIsOffered() {
        assertEquals(Optional.of(gold), upgrade.offered(placed, of("chest_gold", 1)));
        assertEquals(Optional.empty(), upgrade.offered(placed, of("chest_iron", 1)));
        assertEquals(Optional.empty(), upgrade.offered(drawer(null, gold), of("chest_iron", 1)));
        assertEquals(Optional.empty(), upgrade.offered(placed, of("STONE", 1)));
        ItemStack full = of("chest_gold", 1);
        when(items.boundId(full)).thenReturn(Optional.of(UUID.randomUUID()));
        assertEquals(Optional.empty(), upgrade.offered(placed, full), "gastarlo perdería lo de dentro");
        assertEquals(Optional.empty(), upgrade.offered(drawer(single()), of("chest_gold", 1)));
    }

    @Test void theOldOneComesToTheHandWhenTheBaseConfirms() {
        upgrade.run(player, placed, gold);
        assertNull(mine[0], "ni uno ni otro mientras tanto");
        base.complete(null);
        assertEquals("chest_iron", stacks.kind(mine[0]));
        verify(player, atLeastOnce()).saveData();
    }

    @Test void ifTheBaseFailsItGetsItsOwnBack() {
        upgrade.run(player, placed, gold);
        base.completeExceptionally(new RuntimeException("no"));
        assertEquals("chest_gold", stacks.kind(mine[0]));
    }

    @Test void withMoreInTheHandTheOldOneGoesToThePockets() {
        mine[0] = of("chest_gold", 3);
        upgrade.run(player, placed, gold);
        base.complete(null);
        assertEquals(2, mine[0].getAmount());
        assertEquals("chest_iron", stacks.kind(mine[20]));
    }

    @Test void nothingIsSpentIfItIsBusyOrInCreative() {
        when(devices.ready(placed)).thenReturn(false);
        upgrade.run(player, placed, gold);
        assertEquals(1, mine[0].getAmount());
        verify(devices, never()).retype(any(), any());
        when(devices.ready(placed)).thenReturn(true);
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        upgrade.run(player, placed, gold);
        base.complete(null);
        assertEquals("chest_gold", stacks.kind(mine[0]));
    }

    /** Lo del cursor no está en su archivo: hay que volver a guardarlo cuando lo suelte. */
    @Test void whoeverHoldsSomethingIsSavedAgain() {
        saves.touch(player);
        ItemStack held = of("STONE", 1);
        when(player.getItemOnCursor()).thenReturn(held);
        saves.players();
        assertFalse(saves.saved(player));
        ItemStack air = stacks.air();
        when(player.getItemOnCursor()).thenReturn(air);
        saves.players();
        assertTrue(saves.saved(player));
        verify(player, times(2)).saveData();
    }

    @Test void withFewerSlotsInItsFileNothingIsLost() {
        Device big = new Device(UUID.randomUUID(), gold, placed.pos, placed.owner, "PRIVATE", placed.state, new java.util.HashMap<>(),
                new com.sack.rpgroll.utilities.device.DeviceInventory(135, stacks));
        big.inventory.set(100, of("STONE", 5));
        Device small = Device.fromRow(big.toRow(), iron, stacks);
        assertEquals(5, iron.count(small, of("STONE", 1)));
        assertEquals(90, Device.fromRow(placed.toRow(), iron, stacks).inventory.size());
    }
}
