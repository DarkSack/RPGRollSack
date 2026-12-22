package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookListenerTest {

    private final Screen screen = new Screen();
    private final BookListener listener = new BookListener(screen.services, block -> block.getType() == Material.CHEST);

    private void use(String item, Block block) {
        ItemStack hand = Live.stack(own(item), 1);
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(block == null ? Action.RIGHT_CLICK_AIR : Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getPlayer()).thenReturn(screen.player);
        when(e.getItem()).thenReturn(hand);
        when(e.getClickedBlock()).thenReturn(block);
        when(e.useItemInHand()).thenReturn(Event.Result.DEFAULT);
        when(e.useInteractedBlock()).thenReturn(block == null ? Event.Result.DENY : Event.Result.ALLOW);
        screen.withServer(() -> listener.onInteract(e));
    }

    @Test
    void opensTheBook() {
        use("flour", null);
        assertNull(screen.current());
        Block chest = screen.world.block(1, 64, 1);
        chest.setType(Material.CHEST);
        use("recipe_book", chest);
        assertNull(screen.current());
        use("recipe_book", null);
        assertInstanceOf(BookMenu.class, screen.current());
    }
}
