package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationState;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La despensa, la cocina conectada y «Preparar todo». */
class KitchenMenusTest {

    private final Screen s = new Screen(Live.stack(own("mc:wheat"), 8), Live.stack(own("mc:diamond_sword"), 1));
    private final Station pantry = put(StationKind.PANTRY, 0);

    private Station put(StationKind kind, int x) {
        when(s.player.hasPermission("rpgcooking.admin")).thenReturn(false);
        return s.world.service.place(s.player, s.world.block(x, 64, 0), kind);
    }

    private Map<ItemRef, Integer> stored() {
        return Live.count(pantry.state().outputs().toArray(ItemStack[]::new));
    }

    private void open() {
        s.open(() -> new PantryMenu(s.player, s.services, pantry));
    }

    @Test
    void storesAndGivesBack() {
        open();
        s.clickBag(1, ClickType.LEFT);
        verify(s.lang).send(s.player, "pantry.only_kitchen");
        s.clickBag(0, ClickType.LEFT);
        assertEquals(Map.of(own("mc:wheat"), 8), stored());
        assertNull(s.bag.getItem(0));
        s.click(0);
        assertEquals(Map.of(), stored());
        assertEquals(8, Live.count(s.bag.getStorageContents()).get(own("mc:wheat")));
    }

    /** Es de lo que se avisa a los demás plugins. */
    @Test
    void tellsWhatWasCooked() {
        for (String dish : List.of("flour", "tomato_soup")) {
            s.cooks.finished(s.player.getUniqueId(), s.world.content.recipe(dish).orElseThrow(), Live.stack(own(dish), 2),
                    new com.sack.rpgroll.cooking.station.Hand(0, 1, 1));
        }
        assertEquals(List.of("flour 2 false", "tomato_soup 2 true"), s.told);
    }

    @Test
    void theOwnerChoosesWhoEnters() {
        Player leo = s.player(Live.inventory(new ItemStack[36]));
        when(leo.hasPermission("rpgcooking.admin")).thenReturn(false);
        when(s.world.world.getPlayers()).thenReturn(List.of(s.player, leo));
        open();
        s.click(PantryMenu.TRUST);
        assertEquals("GLASS_PANE", s.at(22).split(" ")[0], "a quien está oculto no se le ve");
        when(s.player.canSee(leo)).thenReturn(true);
        s.click(PagedMenu.BACK);
        s.click(PantryMenu.TRUST);
        assertEquals(1, s.between(0, 44).size());
        s.click(0);
        assertTrue(pantry.state().trusted().containsKey(leo.getUniqueId()));
        s.click(PagedMenu.BACK);
        assertTrue(s.at(PantryMenu.ACCESS).contains("TRUSTED"), s.at(PantryMenu.ACCESS));
        assertTrue(s.world.service.allowed(leo, pantry));
        s.click(PantryMenu.ACCESS);
        assertEquals(StationState.Access.PUBLIC, pantry.state().access());
        s.withServer(() -> new PantryMenu(leo, s.services, pantry).open());
        assertTrue(s.at(leo, PantryMenu.ACCESS).contains("pantry.only_owner"), s.at(leo, PantryMenu.ACCESS));
        s.click(PantryMenu.CLOSE);
        assertNull(s.current());
    }

    @Test
    void preparesAnOrderFromTheKitchen() {
        put(StationKind.MILL, 1);
        put(StationKind.COUNTER, 2);
        open();
        s.click(PantryMenu.KITCHEN);
        assertInstanceOf(KitchenMenu.class, s.current());
        assertEquals(3, s.between(0, 26).size());
        s.click(KitchenMenu.PREPARE);
        assertInstanceOf(PickMenu.class, s.current());
        assertTrue(s.at(0).contains("flour") && s.at(0).contains("chain.can"), s.at(0));
        s.click(0);
        assertInstanceOf(ChainMenu.class, s.current());
        assertEquals("", s.at(ChainMenu.LESS));
        s.click(ChainMenu.MORE);
        assertTrue(s.at(ChainMenu.GO).contains("chain.start"), s.at(ChainMenu.GO));
        for (int i = 0; i < 6; i++) {
            s.click(ChainMenu.MORE);
        }
        assertTrue(s.at(ChainMenu.GO).contains("chain.not_ready"), "8 trigos no dan para 8 tandas");
        for (int i = 0; i < 6; i++) {
            s.click(ChainMenu.LESS);
        }
        s.click(ChainMenu.GO);
        verify(s.lang).send(s.player, "chain.started");
        assertInstanceOf(KitchenMenu.class, s.current());
        assertEquals(1, s.between(KitchenMenu.CHAINS, KitchenMenu.CHAINS + 8).size());
        s.click(KitchenMenu.CHAINS);
        s.withServer(() -> ((ChainMenu) s.current()).tick());
        assertTrue(s.at(ChainMenu.GO).contains("chain.cancel"), s.at(ChainMenu.GO));
        s.click(ChainMenu.GO);
        assertTrue(pantry.state().chains().isEmpty());
        s.withServer(() -> ((KitchenMenu) s.current()).tick());
        assertEquals("", s.at(KitchenMenu.CHAINS));
    }

    @Test
    void theRecipePreparesHere() {
        s.open(() -> new RecipeMenu(s.player, s.services, own("flour"), () -> { }));
        s.click(RecipeMenu.PREPARE);
        assertInstanceOf(ChainMenu.class, s.current());
        s.world.service.breakAt(pantry, false);
        s.click(ChainMenu.GO);
        verify(s.lang).send(s.player, "chain.no_pantry");
    }

    @Test
    void withoutKitchenItSaysSo() {
        s.world.service.breakAt(pantry, false);
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.KITCHEN);
        verify(s.lang).send(eq(s.player), eq("kitchen.none"), any(Object[].class));
    }
}
