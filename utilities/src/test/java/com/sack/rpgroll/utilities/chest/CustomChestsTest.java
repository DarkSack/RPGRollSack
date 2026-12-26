package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.common.block.ItemContainer;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomChestsTest {
    private final Block cell = mock(Block.class);
    private final ItemContainer drawer = mock(ItemContainer.class);
    private final List<String> logged = new ArrayList<>();
    private final CustomChests chests = new CustomChests(b -> b == cell ? Optional.of(drawer) : Optional.empty(), (m, e) -> logged.add(m));

    private static ItemStack stack(int amount) {
        ItemStack s = mock(ItemStack.class);
        when(s.getAmount()).thenReturn(amount);
        when(s.asQuantity(anyInt())).thenAnswer(i -> stack(i.getArgument(0)));
        return s;
    }

    @Test void aSlotIsAStackHoweverMuchItHolds() {
        when(drawer.slots()).thenReturn(3);
        ItemStack one = stack(1);
        when(drawer.item(anyInt())).thenReturn(one);
        when(drawer.amount(0)).thenReturn(100_000L);
        when(drawer.amount(1)).thenReturn(0L);
        when(drawer.amount(2)).thenReturn(5_000_000_000L);
        ItemStack[] has = chests.contents(cell);
        assertEquals(100_000, has[0].getAmount());
        assertNull(has[1]);
        assertEquals(Integer.MAX_VALUE, has[2].getAmount());
    }

    @Test void whatIsNotOneIsNothing() {
        assertFalse(chests.is(mock(Block.class)));
        assertTrue(chests.is(cell));
    }

    /** Un fallo del otro plugin no para las tuberías: ahí no hay nada, no entra nada y no sale nada. */
    @Test void oneThatFailsMovesNothingAndIsLoggedOnce() {
        when(drawer.slots()).thenThrow(new IllegalStateException("roto"));
        when(drawer.insert(any(), anyBoolean())).thenThrow(new NoSuchMethodError("insert"));
        when(drawer.take(anyInt(), anyInt())).thenThrow(new IllegalStateException("roto"));
        when(drawer.may(any())).thenThrow(new IllegalStateException("roto"));
        assertEquals(0, chests.contents(cell).length);
        assertEquals(0, chests.insert(cell, stack(5), false));
        assertEquals(0, chests.take(cell, 0, 5));
        assertFalse(chests.may(cell, mock(Player.class)));
        assertEquals(1, logged.size());
    }

    /** Uno mal hecho no puede crear ni perder objetos con una respuesta imposible. */
    @Test void anImpossibleAnswerIsCut() {
        when(drawer.insert(any(), anyBoolean())).thenReturn(99);
        when(drawer.take(anyInt(), anyInt())).thenReturn(-3);
        assertEquals(5, chests.insert(cell, stack(5), false));
        assertEquals(0, chests.take(cell, 0, 5));
    }
}
