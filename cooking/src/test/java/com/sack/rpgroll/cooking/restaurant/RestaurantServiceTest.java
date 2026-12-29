package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** El dinero y los platos: pase lo que pase, ni sobran ni faltan. */
class RestaurantServiceTest {

    private static final ItemRef TACO = ItemRef.own("beef_taco");
    private final World world = new World();
    private final Books books = new Books();
    private final Purse purse = new Purse();
    private final YamlConfiguration config = new YamlConfiguration();
    private final Map<UUID, Player> online = new HashMap<>();
    private final List<String> news = new ArrayList<>();
    private MockedStatic<Bukkit> bukkit;
    private long now = 5_000_000;
    private volatile boolean enabled = true;
    private Player owner;
    private Player customer;
    private Station pantry;
    private RestaurantService service;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld(any(UUID.class))).thenReturn(world.world);
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(i -> online.get(i.<UUID>getArgument(0)));
        world.content = Bundled.get();
        owner = person();
        customer = person();
        pantry = world.service.place(owner, world.block(0, 64, 0), StationKind.PANTRY);
        service = start();
        assertTrue(service.create(owner, pantry, "Casa Ana"));
        assertTrue(service.price(owner, pantry, "beef_taco", 30.0));
        assertTrue(service.serve(owner, pantry, true));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private Player person() {
        Player player = world.player(Live.inventory(new ItemStack[36]));
        when(player.hasPermission("rpgcooking.admin")).thenReturn(false);
        online.put(player.getUniqueId(), player);
        return player;
    }

    private RestaurantService start() {
        return new RestaurantService(books, world.service, purse, () -> RestaurantRules.read(config), () -> now, task -> {
            if (enabled) {
                task.run();
            }
        }, new RestaurantService.Listener() {
            @Override
            public void ordered(Restaurant restaurant, Order order) {
                news.add("pedido " + order.dish());
            }

            @Override
            public void served(Restaurant restaurant, Order order) {
                news.add("servido " + order.dish());
            }

            @Override
            public void refunded(Order order) {
                news.add("devuelto " + order.dish());
            }
        });
    }

    private Restaurant place() {
        return service.of(pantry).orElseThrow();
    }

    private RestaurantService.Result order(double seen) {
        return service.order(customer, place(), "beef_taco", seen);
    }

    private void cooked(int amount) {
        world.service.putBack(pantry, Live.stack(TACO, amount));
    }

    private int tacos(Player player) {
        return Live.count(player.getInventory().getStorageContents()).getOrDefault(TACO, 0);
    }

    private int left() {
        return Live.count(pantry.state().outputs().toArray(ItemStack[]::new)).getOrDefault(TACO, 0);
    }

    private void money(double customerHas, double ownerHas) {
        assertEquals(customerHas, purse.of(customer));
        assertEquals(ownerHas, purse.of(owner));
    }

    @Test
    void paysTheOwnerOnlyWhenServed() {
        assertEquals(RestaurantService.Result.OK, order(30));
        service.tick();
        money(70, 100);
        cooked(3);
        service.tick();
        service.tick();
        money(70, 130);
        assertEquals(1, tacos(customer));
        assertEquals(2, left());
        assertTrue(books.orders.isEmpty());
        assertEquals(List.of("pedido beef_taco", "servido beef_taco"), news);
    }

    @Test
    void servesOnlyWhoIsThereWithRoom() {
        cooked(1);
        order(30);
        when(customer.getLocation()).thenReturn(new Location(world.world, 200, 64, 0));
        service.tick();
        when(customer.getLocation()).thenReturn(new Location(world.world, 1, 64, 0));
        online.remove(customer.getUniqueId());
        service.tick();
        online.put(customer.getUniqueId(), customer);
        for (int i = 0; i < 36; i++) {
            customer.getInventory().setItem(i, Live.stack(ItemRef.parse("minecraft:dirt"), 64));
        }
        service.tick();
        assertEquals(1, left());
        money(70, 100);
        customer.getInventory().setItem(0, null);
        service.tick();
        assertEquals(0, left());
        money(70, 130);
    }

    @Test
    void oneDishIsNotSoldTwice() {
        cooked(1);
        order(30);
        order(30);
        books.slow = true;
        service.tick();
        assertEquals(1, books.waiting.size());
        books.answer();
        assertEquals(1, tacos(customer));
        assertEquals(1, service.orders(place()).size());
        money(40, 130);
    }

    @Test
    void neverServesAndRefundsTheSameOrder() {
        cooked(1);
        order(30);
        UUID id = service.orders(place()).getFirst().id();
        books.slow = true;
        service.tick();
        assertFalse(service.cancel(customer, id));
        now += 10_000_000;
        service.tick();
        service.remove(owner, pantry);
        books.answer();
        books.answer();
        money(70, 130);
        assertEquals(1, tacos(customer));
    }

    @Test
    void givesTheMoneyBack() {
        order(30);
        assertFalse(service.cancel(owner, service.orders(place()).getFirst().id()));
        assertTrue(service.cancel(customer, service.orders(place()).getFirst().id()));
        money(100, 100);
        order(30);
        now += 30 * 60_000 - 1;
        service.tick();
        money(70, 100);
        now++;
        service.tick();
        money(100, 100);
        order(30);
        service.price(owner, pantry, "beef_taco", null);
        money(100, 100);
        service.price(owner, pantry, "beef_taco", 30.0);
        order(30);
        service.remove(owner, pantry);
        money(100, 100);
        assertTrue(books.orders.isEmpty());
        assertTrue(books.restaurants.isEmpty());
    }

    @Test
    void aBrokenPantryClosesTheRestaurant() {
        order(30);
        world.service.breakAt(pantry, true);
        service.tick();
        money(100, 100);
        assertTrue(books.restaurants.isEmpty());
    }

    @Test
    void anUnloadedPantryIsStillThere() {
        cooked(1);
        order(30);
        world.service.unload(world.chunk);
        service.tick();
        assertEquals(1, books.restaurants.size());
        money(70, 100);
        world.service.load(world.chunk);
        service.tick();
        money(70, 130);
    }

    @Test
    void survivesARestart() {
        order(30);
        service.close();
        service = start();
        cooked(1);
        service.tick();
        money(70, 130);
        assertEquals("Casa Ana", place().name());
        assertEquals(1, tacos(customer));
    }

    @Test
    void aBrokenDatabaseLosesNothing() {
        books.broken = true;
        assertEquals(RestaurantService.Result.OK, order(30));
        money(100, 100);
        books.broken = false;
        cooked(1);
        order(30);
        books.broken = true;
        service.tick();
        assertEquals(1, left());
        assertEquals(0, tacos(customer));
        money(70, 100);
        books.broken = false;
        now += RestaurantService.RETRY;
        service.tick();
        assertEquals(0, left());
        money(70, 130);
    }

    /** Otro servidor con la misma base se adelantó. */
    @Test
    void whoDidNotCloseItDoesNotPay() {
        cooked(1);
        order(30);
        books.orders.clear();
        service.tick();
        money(70, 100);
        assertEquals(1, left());
        assertTrue(service.orders(place()).isEmpty());
    }

    @Test
    void whoLeavesWhileItIsServedGetsTheMoney() {
        cooked(1);
        order(30);
        books.slow = true;
        service.tick();
        online.remove(customer.getUniqueId());
        books.answer();
        money(100, 100);
        assertEquals(1, left());
    }

    @Test
    void finishesWhatWasHalfDoneBeforeStopping() {
        cooked(1);
        order(30);
        books.slow = true;
        service.tick();
        enabled = false; // apagándose, el programador de tareas ya no corre nada
        Thread.ofVirtual().start(books::answer);
        service.close();
        money(70, 130);
        assertEquals(1, tacos(customer));
    }

    @Test
    void chargesOnlyWhatWasSeen() {
        service.price(owner, pantry, "beef_taco", 45.0);
        assertEquals(RestaurantService.Result.CHANGED, order(30));
        assertEquals(RestaurantService.Result.OK, order(45));
        service.price(owner, pantry, "beef_taco", 90.0);
        assertEquals(RestaurantService.Result.NO_MONEY, order(90));
        service.serve(owner, pantry, false);
        assertEquals(RestaurantService.Result.CLOSED, order(90));
        money(55, 100);
        cooked(1);
        service.tick(); // cerrado, pero lo pedido se sirve, al precio de entonces
        money(55, 145);
    }

    @Test
    void limitsOrdersAndRestaurants() {
        config.set("restaurants.orders-per-customer", 1);
        config.set("restaurants.per-player", 1);
        order(30);
        assertEquals(RestaurantService.Result.TOO_MANY, order(30));
        money(70, 100);
        Station other = world.service.place(owner, world.block(0, 64, 4), StationKind.PANTRY);
        assertFalse(service.create(owner, other, "Otro"));
        assertFalse(service.create(owner, pantry, "Otro"));
    }

    @Test
    void withoutEconomyItIsFree() {
        purse.available = false;
        assertEquals(RestaurantService.Result.OK, order(0));
        cooked(1);
        service.tick();
        assertEquals(1, tacos(customer));
        money(100, 100);
    }

    @Test
    void onlyThoseOfTheHouseChangeIt() {
        assertFalse(service.price(customer, pantry, "beef_taco", 1.0));
        assertFalse(service.remove(customer, pantry));
        assertFalse(service.serve(customer, pantry, false));
        assertFalse(service.rename(customer, pantry, "Mío"));
        assertTrue(world.service.trust(owner, pantry, customer.getUniqueId(), "Leo"));
        assertTrue(service.rename(customer, pantry, "x".repeat(50)));
        assertEquals(RestaurantService.MAX_NAME, place().name().length());
        assertEquals(owner.getUniqueId(), place().owner());
    }

    @Test
    void rejectsWhatCannotBeSold() {
        for (double price : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY, 2_000_000}) {
            assertFalse(service.price(owner, pantry, "beef_taco", price), "" + price);
        }
        assertFalse(service.price(owner, pantry, "salt", 5.0));
        assertFalse(service.price(owner, pantry, "no_existe", 5.0));
        assertTrue(service.suggested("beef_taco") >= 1);
    }

    @Test
    void aTableKnowsItsRestaurant() {
        Station near = world.service.place(owner, world.block(9, 64, 9), StationKind.TABLE);
        Station foreign = world.service.place(customer, world.block(9, 64, 11), StationKind.TABLE);
        assertEquals("Casa Ana", service.forTable(near).orElseThrow().name());
        assertTrue(service.forTable(foreign).isEmpty());
        config.set("restaurants.table-range", 8);
        assertTrue(service.forTable(near).isEmpty());
    }

    @Test
    void nothingIsSoldUntilTheDatabaseAnswers() {
        books.slow = true;
        RestaurantService late = start();
        assertFalse(late.available());
        assertFalse(late.create(owner, pantry, "Otro"));
        late.tick();
        books.answer();
        assertTrue(late.available());
    }
}
