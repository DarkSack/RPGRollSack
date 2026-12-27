package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

class ChestListenerTest {
    final ChestStore store = mock(ChestStore.class);
    final ChestWatch watch = mock(ChestWatch.class);
    final LangManager lang = mock(LangManager.class);
    final ChestListener listener = new ChestListener(store, lang, watch);
    final World world = mock(World.class);

    @BeforeEach void setUp() {
        when(world.getName()).thenReturn("w");
    }

    private Block block(int x) {
        Block b = mock(Block.class);
        when(b.getWorld()).thenReturn(world);
        when(b.getX()).thenReturn(x);
        when(b.getY()).thenReturn(64);
        return b;
    }

    private static BlockPos at(int x) { return new BlockPos("w", x, 64, 0); }

    private InventoryOpenEvent open(org.bukkit.inventory.InventoryHolder h) {
        Inventory inv = mock(Inventory.class);
        when(inv.getHolder(anyBoolean())).thenReturn(h);
        InventoryOpenEvent e = mock(InventoryOpenEvent.class);
        when(e.getInventory()).thenReturn(inv);
        when(e.getPlayer()).thenReturn(mock(Player.class));
        return e;
    }

    private Chest chest(int x) {
        Block b = block(x);
        Chest c = mock(Chest.class);
        when(c.getBlock()).thenReturn(b);
        return c;
    }

    @Test void oneThatIsNotComparedDoesNotOpen() {
        when(store.waiting(at(5))).thenReturn(true);
        InventoryOpenEvent single = open(chest(5));
        listener.onOpen(single);
        verify(single).setCancelled(true);
        Chest left = chest(4);
        Chest right = chest(5);
        DoubleChest d = mock(DoubleChest.class);
        when(d.getLeftSide(false)).thenReturn(left);
        when(d.getRightSide(false)).thenReturn(right);
        InventoryOpenEvent both = open(d);
        listener.onOpen(both);
        verify(both).setCancelled(true);
        verify(lang, times(2)).send(any(), eq("chest.waiting"));
        InventoryOpenEvent other = open(chest(4));
        listener.onOpen(other);
        InventoryOpenEvent menu = open(null);
        listener.onOpen(menu);
        verify(other, never()).setCancelled(anyBoolean());
        verify(menu, never()).setCancelled(anyBoolean());
    }

    @Test void breakingOrBlowingItUpEndsIt() {
        Block b = block(5);
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(b);
        listener.onBreak(e);
        verify(store).onGone(at(5));
        Block one = block(6);
        Block two = block(7);
        EntityExplodeEvent boom = mock(EntityExplodeEvent.class);
        when(boom.blockList()).thenReturn(List.of(one, two));
        listener.onEntityExplode(boom);
        verify(store).onGone(at(6));
        verify(store).onGone(at(7));
    }

    @Test void whoDrawsTheArmsHearsOfWhatChanges() {
        Block placed = block(1);
        var place = mock(org.bukkit.event.block.BlockPlaceEvent.class);
        when(place.getBlockPlaced()).thenReturn(placed);
        listener.onPlace(place);
        verify(watch).changed(placed);
        Block broken = block(2);
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(broken);
        listener.onBreak(e);
        verify(watch).changed(broken);
        Block blown = block(3);
        EntityExplodeEvent boom = mock(EntityExplodeEvent.class);
        when(boom.blockList()).thenReturn(List.of(blown));
        listener.onEntityExplode(boom);
        verify(watch).changed(blown);
        Chunk c = mock(Chunk.class);
        when(c.getWorld()).thenReturn(world);
        ChunkLoadEvent in = mock(ChunkLoadEvent.class);
        when(in.getChunk()).thenReturn(c);
        listener.onLoad(in);
        verify(watch).loaded(new ChunkKey("w", 0, 0));
    }

    /** Un pistón rompe las shulkers que empuja. */
    @Test void aPistonEndsIt() {
        Block b = block(5);
        var e = mock(org.bukkit.event.block.BlockPistonExtendEvent.class);
        when(e.getBlocks()).thenReturn(List.of(b));
        listener.onPiston(e);
        verify(store).onGone(at(5));
    }

    @Test void theOnesOfOtherPluginsComeAndGo() {
        Block b = block(5);
        ItemContainer c = mock(ItemContainer.class);
        when(c.anchor()).thenReturn(b);
        Block top = block(6);
        when(c.cells()).thenReturn(List.of(b, top));
        var boxes = new CustomChestListener(store, watch);
        boxes.onChange(new ItemContainerEvent(c, ItemContainerEvent.Change.APPEARED));
        verify(store).onBox(at(5));
        verify(watch).changed(b);
        verify(watch).changed(top);
        boxes.onChange(new ItemContainerEvent(c, ItemContainerEvent.Change.UNLOADED));
        verifyNoMoreInteractions(watch);          // sigue ahí: su brazo no se quita
        verify(store).onBoxUnload(at(5));
        boxes.onChange(new ItemContainerEvent(c, ItemContainerEvent.Change.REMOVED));
        verify(store).onGone(at(5));
        verify(watch, times(2)).changed(b);
        verifyNoMoreInteractions(store);
    }

    /** Lo que se cancela no rompe nada, y se escucha después que nadie. */
    @Test void onlyWhatReallyHappens() {
        for (var m : ChestListener.class.getDeclaredMethods()) {
            EventHandler h = m.getAnnotation(EventHandler.class);
            if (h == null || !List.of("onBreak", "onEntityExplode", "onBlockExplode", "onEntityChange", "onPiston", "onPlace").contains(m.getName())) continue;
            assertTrue(h.ignoreCancelled(), m.getName());
            assertEquals(org.bukkit.event.EventPriority.MONITOR, h.priority(), m.getName());
        }
        assertEquals(6, Arrays.stream(ChestListener.class.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(EventHandler.class)
                && m.getAnnotation(EventHandler.class).priority() == org.bukkit.event.EventPriority.MONITOR && m.getAnnotation(EventHandler.class).ignoreCancelled()).count());
    }

    /** Raspar o encerar un cofre de cobre lo cambia de bloque, pero sigue siendo el mismo cofre. */
    @Test void aScrapedCopperChestIsStillTheSame() {
        org.bukkit.block.Block b = mock(org.bukkit.block.Block.class);
        when(b.getWorld()).thenReturn(world);
        var e = mock(org.bukkit.event.entity.EntityChangeBlockEvent.class);
        when(e.getBlock()).thenReturn(b);
        when(e.getTo()).thenReturn(org.bukkit.Material.WAXED_COPPER_CHEST);
        listener.onEntityChange(e);
        verify(store, never()).onGone(any());
        when(e.getTo()).thenReturn(org.bukkit.Material.AIR);
        listener.onEntityChange(e);
        verify(store).onGone(any());
    }

    @Test void chunksComeAndGo() {
        Chunk c = mock(Chunk.class);
        when(c.getWorld()).thenReturn(world);
        when(c.getX()).thenReturn(3);
        ChunkLoadEvent in = mock(ChunkLoadEvent.class);
        when(in.getChunk()).thenReturn(c);
        when(in.isNewChunk()).thenReturn(true);
        listener.onLoad(in);
        verify(store).onChunk(new ChunkKey("w", 3, 0), true);
        ChunkUnloadEvent out = mock(ChunkUnloadEvent.class);
        when(out.getChunk()).thenReturn(c);
        listener.onUnload(out);
        verify(store).onUnload(new ChunkKey("w", 3, 0));
    }
}
