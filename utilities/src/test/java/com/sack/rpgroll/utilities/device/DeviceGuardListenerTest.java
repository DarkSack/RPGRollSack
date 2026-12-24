package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.device.DeviceGuardListener.ExplosionPolicy;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.entity.Enderman;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeviceGuardListenerTest {
    private final ChunkIndex index = new ChunkIndex();
    private final DeviceService service = mock(DeviceService.class);
    private final World world = mock(World.class);

    DeviceGuardListenerTest() {
        when(world.getName()).thenReturn("w");
    }

    private Block block(int x, int y, int z) {
        Block b = mock(Block.class);
        when(b.getWorld()).thenReturn(world);
        when(b.getX()).thenReturn(x);
        when(b.getY()).thenReturn(y);
        when(b.getZ()).thenReturn(z);
        // el destino de un empuje hacia el este
        when(b.getRelative(BlockFace.EAST)).thenAnswer(i -> block(x + 1, y, z));
        when(b.getRelative(BlockFace.WEST)).thenAnswer(i -> block(x - 1, y, z));
        return b;
    }

    private Device carrierAt(int x, int y, int z) {
        Device d = new Device(UUID.randomUUID(), null, new BlockPos("w", x, y, z), UUID.randomUUID(), "PRIVATE",
                null, null, null);
        index.put(d);
        return d;
    }

    private BlockPistonExtendEvent pushEast(Block piston, List<Block> moved) {
        BlockPistonExtendEvent e = mock(BlockPistonExtendEvent.class);
        when(e.getBlock()).thenReturn(piston);
        when(e.getBlocks()).thenReturn(moved);
        when(e.getDirection()).thenReturn(BlockFace.EAST);
        return e;
    }

    /** Una flecha cambiaría la señal de un detector: su portador es una diana. */
    @Test void projectilesOnATargetCarrierDoNothing() {
        var type = mock(com.sack.rpgroll.utilities.api.DeviceType.class);
        when(type.carrier()).thenReturn(Material.TARGET);
        index.put(new Device(UUID.randomUUID(), type, new BlockPos("w", 5, 64, 0), UUID.randomUUID(), "PRIVATE", null, null, null));
        var listener = new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE);
        for (int x : new int[] {5, 9}) {
            var e = mock(org.bukkit.event.entity.ProjectileHitEvent.class);
            Block b = block(x, 64, 0);
            when(b.getType()).thenReturn(Material.TARGET);
            when(e.getHitBlock()).thenReturn(b);
            listener.onProjectile(e);
            verify(e, times(x == 5 ? 1 : 0)).setCancelled(true);
        }
        listener.onProjectile(mock(org.bukkit.event.entity.ProjectileHitEvent.class)); // dio a una entidad
    }

    @Test void pistonPushingACarrierIsCancelled() {
        carrierAt(5, 64, 0);
        var e = pushEast(block(3, 64, 0), List.of(block(5, 64, 0)));
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onPistonExtend(e);
        verify(e).setCancelled(true);
    }

    @Test void pistonPushingIntoACarrierPositionIsCancelled() {
        carrierAt(5, 64, 0);
        var e = pushEast(block(2, 64, 0), List.of(block(4, 64, 0))); // el bloque va a parar sobre el portador
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onPistonExtend(e);
        verify(e).setCancelled(true);
    }

    @Test void immuneExplosionRemovesCarriersFromBlockList() {
        carrierAt(5, 64, 0);
        Block stone = block(9, 64, 0);
        List<Block> list = new ArrayList<>(List.of(block(5, 64, 0), stone));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(list);
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onEntityExplode(e);
        assertEquals(List.of(stone), list);
        verify(service, never()).breakDevice(any(), any());
    }

    @Test void breakExplosionBreaksThroughTheJournal() {
        Device d = carrierAt(5, 64, 0);
        List<Block> list = new ArrayList<>(List.of(block(5, 64, 0)));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(list);
        new DeviceGuardListener(index, service, ExplosionPolicy.BREAK).onEntityExplode(e);
        assertEquals(0, list.size());
        verify(service).breakDevice(d, null);
    }

    @Test void endermanCannotTakeACarrier() {
        carrierAt(5, 64, 0);
        EntityChangeBlockEvent e = mock(EntityChangeBlockEvent.class);
        Block target = block(5, 64, 0);
        Enderman enderman = mock(Enderman.class);
        when(e.getBlock()).thenReturn(target);
        when(e.getEntity()).thenReturn(enderman);
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onEntityChangeBlock(e);
        verify(e).setCancelled(true);
    }

    /** Dispensador en x=4 mirando al este. */
    private BlockDispenseEvent dispense(Material item) {
        Block dispenser = block(4, 64, 0);
        Directional facing = mock(Directional.class);
        when(facing.getFacing()).thenReturn(BlockFace.EAST);
        when(dispenser.getBlockData()).thenReturn(facing);
        ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(item);
        BlockDispenseEvent e = mock(BlockDispenseEvent.class);
        when(e.getBlock()).thenReturn(dispenser);
        when(e.getItem()).thenReturn(stack);
        return e;
    }

    @Test void dispenserCannotWaterlogACarrier() {
        var guard = new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE);
        var free = dispense(Material.WATER_BUCKET);
        guard.onDispense(free);
        verify(free, never()).setCancelled(true);
        carrierAt(5, 64, 0);
        for (Material m : List.of(Material.WATER_BUCKET, Material.COD_BUCKET)) {
            var e = dispense(m);
            guard.onDispense(e);
            verify(e).setCancelled(true);
        }
        for (Material m : List.of(Material.BUCKET, Material.ARROW)) { // el cubo vacío sí puede sacar el agua
            var e = dispense(m);
            guard.onDispense(e);
            verify(e, never()).setCancelled(true);
        }
    }

    /** Pistón en x=3 mirando al este; el bloque pegajoso en x=5 se mueve a x=4. */
    private BlockPistonRetractEvent pull(List<Block> moved) {
        Block piston = block(3, 64, 0);
        Directional facing = mock(Directional.class);
        when(facing.getFacing()).thenReturn(BlockFace.EAST);
        when(piston.getBlockData()).thenReturn(facing);
        BlockPistonRetractEvent e = mock(BlockPistonRetractEvent.class);
        when(e.getBlock()).thenReturn(piston);
        when(e.getBlocks()).thenReturn(moved);
        when(e.getDirection()).thenReturn(BlockFace.EAST); // trampa: no debe usarse
        return e;
    }

    @Test void stickyPistonPullingACarrierIsCancelled() {
        carrierAt(5, 64, 0);
        var e = pull(List.of(block(5, 64, 0)));
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onPistonRetract(e);
        verify(e).setCancelled(true);
    }

    @Test void retractIsNotCancelledByACarrierBehindTheMovedBlock() {
        carrierAt(6, 64, 0); // detrás del bloque movido, lado contrario al pistón
        var e = pull(List.of(block(5, 64, 0)));
        new DeviceGuardListener(index, service, ExplosionPolicy.IMMUNE).onPistonRetract(e);
        verify(e, never()).setCancelled(true);
    }
}
