package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import com.sack.rpgroll.cooking.item.Live;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StationDisplaysTest {

    private final World world = new World();
    private final StationDisplays displays = new StationDisplays((id, lit) -> mock(ItemStack.class), id -> mock(ItemStack.class),
            item -> new com.sack.rpgroll.cooking.item.Look(item, false));

    private ItemDisplay display(Block block, boolean ours) {
        ItemDisplay display = mock(ItemDisplay.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.has(any(), any())).thenReturn(ours);
        when(display.getPersistentDataContainer()).thenReturn(pdc);
        when(display.isValid()).thenReturn(true);
        Location at = mock(Location.class);
        when(at.getBlock()).thenReturn(block);
        when(display.getLocation()).thenReturn(at);
        return display;
    }

    @Test
    void keepsOnePerStationAndNoOrphans() {
        Station mill = world.place(StationKind.MILL);
        ItemDisplay first = display(mill.block(), true);
        ItemDisplay second = display(mill.block(), true);
        ItemDisplay orphan = display(world.block(5, 64, 5), true);
        ItemDisplay foreign = display(world.block(6, 64, 5), false);
        when(world.chunk.getEntities()).thenReturn(new Entity[]{first});
        displays.reconcile(List.of(first, second, orphan, foreign), List.of(mill), world.service::at);
        verify(first, never()).remove();
        verify(second).remove();
        verify(orphan).remove();
        verify(foreign, never()).remove();
        verify(first).setItemStack(any());
        verify(world.world, never()).spawn(any(), any(Class.class), any(java.util.function.Consumer.class));
    }

    @Test
    void spawnsTheMissingOne() {
        Station mill = world.place(StationKind.MILL);
        when(world.chunk.getEntities()).thenReturn(new Entity[0]);
        displays.reconcile(List.of(), List.of(mill), world.service::at);
        verify(world.world).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
    }

    @SuppressWarnings("unchecked")
    private ItemDisplay spawning() {
        ItemDisplay part = display(world.block(0, 64, 0), false);
        when(world.world.spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class))).thenAnswer(i -> {
            i.<java.util.function.Consumer<ItemDisplay>>getArgument(2).accept(part);
            return part;
        });
        return part;
    }

    /** La pieza que se mueve solo existe mientras cocina, y nunca se guarda en el mundo. */
    @Test
    void theMovingPartLivesWhileItCooks() {
        Station mill = world.place(StationKind.MILL);
        ItemDisplay base = display(mill.block(), true);
        when(world.chunk.getEntities()).thenReturn(new Entity[]{base});
        ItemDisplay part = spawning();
        displays.show(mill);
        verify(world.world, never()).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
        mill.lit(true);
        displays.show(mill);
        displays.show(mill);
        verify(world.world).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
        verify(part).setPersistent(false);
        mill.lit(false);
        displays.show(mill);
        verify(part).remove();
    }

    @Test
    void movesOnlyForSomeoneWatching() {
        Station mill = world.place(StationKind.MILL);
        ItemDisplay base = display(mill.block(), true);
        when(world.chunk.getEntities()).thenReturn(new Entity[]{base});
        ItemDisplay part = spawning();
        mill.lit(true);
        displays.show(mill);
        clearInvocations(part);
        displays.animate(mill, 1);
        verify(part, never()).setTransformation(any());
        when(part.getTrackedBy()).thenReturn(java.util.Set.of(mock(org.bukkit.entity.Player.class)));
        displays.animate(mill, 2);
        verify(part).setInterpolationDelay(0);
        verify(part).setTransformation(any());
        displays.remove(mill);
        verify(part).remove();
    }

    @Test
    void stationsWithoutAPartStayAsTheyWere() {
        Station oven = world.place(StationKind.OVEN);
        ItemDisplay base = display(oven.block(), true);
        when(world.chunk.getEntities()).thenReturn(new Entity[]{base});
        oven.lit(true);
        displays.show(oven);
        displays.animate(oven, 1);
        verify(world.world, never()).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
    }

    /** Lo primero por recoger se ve encima hasta que no queda nada, en una sola entidad que no se guarda. */
    @Test
    void showsWhatIsReady() {
        Station mill = world.place(StationKind.MILL);
        ItemDisplay shown = spawning();
        displays.showResult(mill);
        verify(world.world, never()).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));

        mill.state().output(2, Live.stack(own("flour"), 3));
        for (int i = 0; i < 10; i++) {
            displays.showResult(mill);
        }
        verify(world.world).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
        verify(shown).setPersistent(false);
        verify(shown).setItemStack(argThat(i -> Live.ref(i).equals(own("flour")) && i.getAmount() == 1));

        mill.state().output(0, Live.stack(own("bran"), 1));
        displays.showResult(mill);
        verify(shown).setItemStack(argThat(i -> Live.ref(i).equals(own("bran"))));
        verify(world.world).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));

        mill.state().output(0, null);
        mill.state().output(2, null);
        displays.showResult(mill);
        verify(shown).remove();
    }

    @Test
    void theResultLeavesWithTheChunkAndTheStation() {
        Station mill = world.place(StationKind.MILL);
        mill.state().output(0, Live.stack(own("flour"), 1));
        ItemDisplay shown = spawning();
        displays.showResult(mill);
        displays.hide(mill);
        verify(shown).remove();
        displays.showResult(mill);
        when(world.chunk.getEntities()).thenReturn(new Entity[0]);
        displays.remove(mill);
        verify(shown, times(2)).remove();
    }

    @Test
    void aKilledResultComesBack() {
        Station mill = world.place(StationKind.MILL);
        mill.state().output(0, Live.stack(own("flour"), 1));
        ItemDisplay shown = spawning();
        displays.showResult(mill);
        when(shown.isValid()).thenReturn(false);
        displays.showResult(mill);
        verify(world.world, times(2)).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
    }
}
