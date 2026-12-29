package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.restaurant.Restaurant;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Montar un restaurante, pedir en su mesa y los concursos, a clics. */
class RestaurantMenusTest {

    private final Screen s = new Screen();
    private final Station pantry = put(StationKind.PANTRY, 0);
    private final Station table = put(StationKind.TABLE, 4);

    private Station put(StationKind kind, int x) {
        when(s.player.hasPermission("rpgcooking.admin")).thenReturn(false);
        return s.world.service.place(s.player, s.world.block(x, 64, 0), kind);
    }

    private Restaurant restaurant() {
        return s.restaurants.of(pantry).orElseThrow();
    }

    /** Abierto y con un plato a su precio propuesto. */
    private double selling() {
        s.open(() -> new RestaurantMenu(s.player, s.services, pantry));
        s.click(RestaurantMenu.OPEN);
        s.click(RestaurantMenu.ADD);
        assertInstanceOf(PickMenu.class, s.current());
        s.click(0);
        assertInstanceOf(PriceMenu.class, s.current());
        s.click(PriceMenu.SAVE);
        s.click(RestaurantMenu.OPEN);
        assertTrue(restaurant().serving());
        return restaurant().card().values().iterator().next();
    }

    @Test
    void setsItUp() {
        double price = selling();
        assertTrue(price >= 1);
        s.click(0);
        s.click(PriceMenu.STEPS.get(5)); // × 10
        s.click(PriceMenu.STEPS.get(2)); // − 1
        s.click(PriceMenu.SAVE);
        assertEquals(price * 10 - 1, restaurant().card().values().iterator().next());
        s.click(0);
        for (int i = 0; i < 12; i++) {
            s.click(PriceMenu.STEPS.getFirst());
        }
        s.click(PriceMenu.STEPS.get(1));
        s.click(PriceMenu.SAVE);
        assertEquals(0, restaurant().card().values().iterator().next());
        s.click(0);
        s.click(PriceMenu.REMOVE);
        assertEquals(Map.of(), restaurant().card());
        s.click(RestaurantMenu.REMOVE);
        assertTrue(s.restaurants.of(pantry).isPresent(), "pide confirmarlo");
        s.click(RestaurantMenu.NAME);
        s.click(RestaurantMenu.REMOVE);
        assertTrue(s.restaurants.of(pantry).isPresent(), "otro clic olvida la confirmación");
        s.click(RestaurantMenu.REMOVE);
        assertFalse(s.restaurants.of(pantry).isPresent());
    }

    @Test
    void aNameTagNamesIt() {
        selling();
        ItemStack tag = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        when(tag.getType()).thenReturn(Material.NAME_TAG);
        when(tag.hasItemMeta()).thenReturn(true);
        when(tag.getItemMeta()).thenReturn(meta);
        s.bag.setItem(3, tag);
        s.clickBag(3, ClickType.LEFT);
        String before = restaurant().name();
        when(meta.hasDisplayName()).thenReturn(true);
        when(meta.displayName()).thenReturn(Component.text("La Olla"));
        s.clickBag(3, ClickType.LEFT);
        assertFalse(before.equals("La Olla"));
        assertEquals("La Olla", restaurant().name());
        assertEquals(tag, s.bag.getItem(3));
    }

    @Test
    void aCustomerOrdersAtTheTable() {
        double price = selling();
        Player leo = s.player(Live.inventory(new ItemStack[36]));
        when(leo.hasPermission("rpgcooking.admin")).thenReturn(false);
        s.withServer(() -> Stations.open(leo, s.services, table));
        CardMenu card = assertInstanceOf(CardMenu.class, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(leo));
        s.withServer(() -> card.clicked(0));
        OrderMenu order = assertInstanceOf(OrderMenu.class, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(leo));
        s.withServer(() -> order.clicked(OrderMenu.PAY));
        assertEquals(100 - price, s.purse.of(leo));
        verify(s.lang).send(leo, "restaurant.sent");
        assertTrue(s.at(leo, CardMenu.ORDERS).contains("restaurant.yours"), s.at(leo, CardMenu.ORDERS));
        // El dueño lo ve y puede ponerse a cocinarlo.
        s.withServer(() -> ((RestaurantMenu) s.current()).tick());
        s.click(RestaurantMenu.ORDERS);
        assertInstanceOf(ChainMenu.class, s.current());
        CardMenu again = assertInstanceOf(CardMenu.class, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(leo));
        s.withServer(() -> again.clicked(CardMenu.ORDERS));
        assertEquals(100, s.purse.of(leo));
        assertEquals("", s.at(leo, CardMenu.ORDERS));
    }

    @Test
    void whoIsNotOfTheHouseOnlyLooks() {
        selling();
        s.world.service.access(s.player, pantry, com.sack.rpgroll.cooking.station.StationState.Access.PUBLIC);
        Player leo = s.player(Live.inventory(new ItemStack[36]));
        when(leo.hasPermission("rpgcooking.admin")).thenReturn(false);
        s.withServer(() -> {
            RestaurantMenu menu = new RestaurantMenu(leo, s.services, pantry);
            menu.open();
            menu.clicked(RestaurantMenu.OPEN);
            menu.clicked(RestaurantMenu.REMOVE);
            menu.clicked(RestaurantMenu.REMOVE);
        });
        assertTrue(restaurant().serving());
        verify(s.lang, org.mockito.Mockito.times(3)).send(leo, "restaurant.not_yours");
    }

    @Test
    void aTableWithoutRestaurantSaysSo() {
        s.withServer(() -> Stations.open(s.player, s.services, table));
        verify(s.lang).send(s.player, "restaurant.no_table", "range", 48);
    }

    @Test
    void aContestFromBeginningToEnd() {
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.CONTEST);
        s.click(ContestMenu.MANAGE); // no administra: ahí no hay nada
        assertInstanceOf(ContestMenu.class, s.current());
        when(s.player.hasPermission("rpgcooking.admin")).thenReturn(true);
        s.open(() -> new ContestMenu(s.player, s.services));
        s.click(ContestMenu.MANAGE);
        int slot = s.slotOf("beef_taco");
        s.click(slot);
        assertInstanceOf(ContestNewMenu.class, s.current());
        s.click(ContestNewMenu.TIMES.get(1));
        assertEquals(s.now + 6 * 3_600_000L, s.contests.open().orElseThrow().ends());
        s.click(ContestMenu.ENTER);
        verify(s.lang).send(s.player, "contest.carry_none");
        s.bag.setItem(0, Live.stack(own("beef_taco"), 1));
        s.click(ContestMenu.ENTER);
        verify(s.lang).send(s.player, "contest.entered");
        assertEquals(1, s.between(ContestMenu.RANKING, ContestMenu.RANKING + 8).size());
        assertFalse(s.at(ContestMenu.YOURS).isEmpty());
        s.click(ContestMenu.MANAGE);
        assertTrue(s.contests.open().isPresent(), "pide confirmarlo");
        s.click(ContestMenu.MANAGE);
        assertTrue(s.contests.open().isEmpty());
        assertTrue(s.at(ContestMenu.DISH).contains("contest.over"), s.at(ContestMenu.DISH));
    }
}
