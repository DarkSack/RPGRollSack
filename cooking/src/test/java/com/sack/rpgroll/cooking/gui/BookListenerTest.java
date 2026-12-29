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
        use(Live.stack(own(item), 1), block);
    }

    private void use(ItemStack hand, Block block) {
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

    @Test
    void opensTheMortarAndTheBag() {
        use("portable_mortar", null);
        assertInstanceOf(MortarMenu.class, screen.current());
        use("ingredient_bag", null);
        assertInstanceOf(BagMenu.class, screen.current());
    }

    /** La página se gasta solo cuando enseña algo. */
    @Test
    void aPageTeachesOnce() {
        screen.progression.set("locks", true);
        ItemStack page = Live.stack(own("page_ramen"), 2);
        use(page, null);
        org.junit.jupiter.api.Assertions.assertEquals(java.util.Set.of("ramen"), screen.chef.learned);
        org.junit.jupiter.api.Assertions.assertEquals(1, page.getAmount());
        use(page, null);
        org.junit.jupiter.api.Assertions.assertEquals(1, page.getAmount());
    }
}
