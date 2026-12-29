package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los restaurantes. Un pedido se paga al hacerlo y se cierra borrándolo de la base: solo quien lo borra paga al dueño o devuelve el
 * dinero, así que nunca pasan las dos cosas ni una dos veces. Todo en el hilo del servidor.
 */
public final class RestaurantService {

    /** Cada cuántos ticks se llama a {@link #tick()}. */
    public static final int PERIOD = 20;
    /** Platos en una carta. */
    public static final int CARD = 27;
    public static final int MAX_NAME = 32;
    /** Milisegundos entre intentos cuando la base falla. */
    static final long RETRY = 30_000;
    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    public enum Result { OK, CLOSED, CHANGED, NO_MONEY, TOO_MANY, UNAVAILABLE }

    /** Lo que pasa con un pedido, para contárselo a quien esté conectado. */
    public interface Listener {
        void ordered(Restaurant restaurant, Order order);

        void served(Restaurant restaurant, Order order);

        void refunded(Order order);
    }

    private final RestaurantStore store;
    private final StationService stations;
    private final Money money;
    private final Supplier<RestaurantRules> rules;
    private final LongSupplier clock;
    private final Executor main;
    private final Listener listener;
    private final Map<UUID, Restaurant> restaurants = new LinkedHashMap<>();
    private final Map<UUID, Order> orders = new LinkedHashMap<>();
    /** Los que la base aún no confirmó, al hacerse o al cerrarse: nadie los toca mientras. */
    private final Set<UUID> busy = new HashSet<>();
    private final Set<CompletableFuture<?>> writing = ConcurrentHashMap.newKeySet();
    private final Queue<Runnable> answers = new ConcurrentLinkedQueue<>();
    private boolean loaded;
    /** Hasta cuándo se deja en paz a una base que falló. */
    private long paused;

    /** @param main vuelve al hilo del servidor */
    public RestaurantService(RestaurantStore store, StationService stations, Money money, Supplier<RestaurantRules> rules, LongSupplier clock,
            Executor main, Listener listener) {
        this.store = store;
        this.stations = stations;
        this.money = money;
        this.rules = rules;
        this.clock = clock;
        this.main = main;
        this.listener = listener;
        when(store.load(), (all, error) -> {
            if (error != null) {
                LOG.log(Level.SEVERE, "No se pudieron leer los restaurantes: siguen cerrados hasta reiniciar. Sus pedidos no se pierden.", error);
                return;
            }
            all.restaurants().forEach(r -> restaurants.put(r.id(), r));
            all.orders().forEach(o -> orders.put(o.id(), o));
            loaded = true;
        });
    }

    /** Lo que responde la base se atiende en el hilo del servidor o, al apagar, en {@link #close()}. */
    private <T> void when(CompletableFuture<T> future, BiConsumer<T, Throwable> answer) {
        CompletableFuture<?> noted = future.whenComplete((value, error) -> answers.add(() -> answer.accept(value, error)));
        writing.add(noted);
        noted.whenComplete((value, error) -> {
            writing.remove(noted);
            main.execute(this::drain);
        });
    }

    private void drain() {
        for (Runnable answer = answers.poll(); answer != null; answer = answers.poll()) {
            try {
                answer.run();
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Falla un pedido de un restaurante", e);
            }
        }
    }

    // ---- el dueño

    /** La base respondió: sin ella no se vende. */
    public boolean available() {
        return loaded;
    }

    public RestaurantRules rules() {
        return rules.get();
    }

    public Money money() {
        return money;
    }

    private static Restaurant.Place place(Block block) {
        return new Restaurant.Place(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    public Optional<Restaurant> of(Station pantry) {
        Restaurant.Place place = place(pantry.block());
        return restaurants.values().stream().filter(r -> r.place().equals(place)).findFirst();
    }

    /** Quien puede cambiar la carta: el dueño de la despensa y las personas de su confianza. */
    public boolean manages(Player player, Station pantry) {
        return loaded && stations.allowed(player, pantry) && stations.manages(player, pantry);
    }

    /** @return false si no puede, ya hay uno o su dueño tiene demasiados */
    public boolean create(Player player, Station pantry, String name) {
        UUID owner = pantry.state().owner();
        if (!manages(player, pantry) || pantry.state().kind() != StationKind.PANTRY || of(pantry).isPresent()
                || restaurants.values().stream().filter(r -> r.owner().equals(owner)).count() >= rules().owned()) {
            return false;
        }
        Restaurant made = new Restaurant(UUID.randomUUID(), owner, clean(name), place(pantry.block()), false, Map.of());
        restaurants.put(made.id(), made);
        save(made);
        return true;
    }

    private static String clean(String name) {
        String one = name.strip();
        return one.substring(0, Math.min(MAX_NAME, one.length()));
    }

    private void save(Restaurant restaurant) {
        when(store.save(restaurant.copy()), (done, error) -> {
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo guardar el restaurante «" + restaurant.name() + "»", error);
            }
        });
    }

    public boolean serve(Player player, Station pantry, boolean serving) {
        return change(player, pantry, r -> r.serving = serving);
    }

    public boolean rename(Player player, Station pantry, String name) {
        return !name.isBlank() && change(player, pantry, r -> r.name = clean(name));
    }

    /** Pone o cambia el precio de un plato; con null lo quita y devuelve lo que se pagó por él. */
    public boolean price(Player player, Station pantry, String dish, Double price) {
        Restaurant restaurant = of(pantry).orElse(null);
        if (restaurant == null || price != null && (!(price >= 0) || price > rules().maxPrice() || !sellable(dish)
                || !restaurant.card().containsKey(dish) && restaurant.card().size() >= CARD)) {
            return false;
        }
        if (!change(player, pantry, r -> r.price(dish, price))) {
            return false;
        }
        if (price == null) {
            orders(restaurant).stream().filter(o -> o.dish().equals(dish)).forEach(this::refund);
        }
        return true;
    }

    private interface Change {
        void apply(Restaurant restaurant);
    }

    private boolean change(Player player, Station pantry, Change change) {
        Restaurant restaurant = of(pantry).orElse(null);
        if (restaurant == null || !manages(player, pantry)) {
            return false;
        }
        change.apply(restaurant);
        save(restaurant);
        return true;
    }

    /** Lo quita y devuelve todo lo pagado que no se entregó. */
    public boolean remove(Player player, Station pantry) {
        Restaurant restaurant = of(pantry).orElse(null);
        if (restaurant == null || !manages(player, pantry)) {
            return false;
        }
        remove(restaurant);
        return true;
    }

    private void remove(Restaurant restaurant) {
        restaurants.remove(restaurant.id());
        when(store.delete(restaurant.id()), (done, error) -> {
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo borrar el restaurante «" + restaurant.name() + "»", error);
            }
        });
        orders(restaurant).forEach(this::refund);
    }

    /** Lo que se puede vender: lo que se come o se bebe. */
    public boolean sellable(String dish) {
        return stations.kitchen().content().item(dish).map(CookItem::kind).filter(k -> k.edible()).isPresent();
    }

    /** Lo que se propone al añadirlo a la carta: según lo que cuesta hacerlo. */
    public double suggested(String dish) {
        return Math.min(rules().maxPrice(), Math.max(1, Math.round(stations.kitchen().effort().value(ItemRef.own(dish)))));
    }

    // ---- el cliente

    /** El de esa mesa: el más cercano del mismo dueño. */
    public Optional<Restaurant> forTable(Station table) {
        Location at = table.block().getLocation();
        return restaurants.values().stream().filter(r -> r.owner().equals(table.state().owner()) && inside(r, at))
                .min(Comparator.comparingDouble(r -> distance(r, at)));
    }

    private static double distance(Restaurant r, Location at) {
        double dx = r.place().x() - at.getX();
        double dy = r.place().y() - at.getY();
        double dz = r.place().z() - at.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private boolean inside(Restaurant r, Location at) {
        return at.getWorld() != null && r.place().world().equals(at.getWorld().getUID())
                && distance(r, at) <= (double) rules().range() * rules().range();
    }

    /** Los que siguen sin entregar, del más antiguo al más nuevo. */
    public List<Order> orders(Restaurant restaurant) {
        return orders.values().stream().filter(o -> o.restaurant().equals(restaurant.id())).toList();
    }

    public List<Order> orders(Restaurant restaurant, UUID customer) {
        return orders(restaurant).stream().filter(o -> o.customer().equals(customer)).toList();
    }

    /** Lo que cuesta de verdad: nada, si no hay economía. */
    public double cost(Restaurant restaurant, String dish) {
        return money.available() ? restaurant.card().getOrDefault(dish, 0.0) : 0;
    }

    /** Cuántos hay ya hechos en su despensa. */
    public int ready(Restaurant restaurant, String dish) {
        return pantry(restaurant).map(p -> stations.kitchen().matcher().count(p.state().outputs()).getOrDefault(ItemRef.own(dish), 0)).orElse(0);
    }

    /** @param seen el precio que vio al pulsar */
    public Result order(Player customer, Restaurant restaurant, String dish, double seen) {
        if (!loaded) {
            return Result.UNAVAILABLE;
        }
        if (restaurants.get(restaurant.id()) != restaurant || !restaurant.serving() || !inside(restaurant, customer.getLocation())) {
            return Result.CLOSED;
        }
        double cost = cost(restaurant, dish);
        if (!restaurant.card().containsKey(dish) || cost != seen || !sellable(dish)) {
            return Result.CHANGED;
        }
        if (orders(restaurant, customer.getUniqueId()).size() >= rules().orders()) {
            return Result.TOO_MANY;
        }
        if (cost > 0 && !money.take(customer, cost)) {
            return Result.NO_MONEY;
        }
        // shortcut: si el servidor muere entre cobrar y escribir el pedido, ese dinero se pierde; son milisegundos.
        Order order = new Order(UUID.randomUUID(), restaurant.id(), customer.getUniqueId(), dish, cost, clock.getAsLong());
        orders.put(order.id(), order);
        busy.add(order.id());
        when(store.add(order), (done, error) -> {
            busy.remove(order.id());
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo guardar un pedido: se devuelve el dinero", error);
                orders.remove(order.id());
                pay(order.customer(), order.price());
                listener.refunded(order);
            } else if (restaurants.get(restaurant.id()) != restaurant) {
                refund(order); // lo quitaron mientras se escribía
            } else {
                listener.ordered(restaurant, order);
            }
        });
        return Result.OK;
    }

    /** El cliente se arrepiente. */
    public boolean cancel(Player customer, UUID id) {
        Order order = orders.get(id);
        if (order == null || !order.customer().equals(customer.getUniqueId()) || busy.contains(id)) {
            return false;
        }
        refund(order);
        return true;
    }

    private void pay(UUID player, double amount) {
        if (amount > 0 && !money.give(player, amount)) {
            LOG.severe("No se pudieron ingresar " + amount + " a " + player + " por un pedido de un restaurante: hay que dárselos a mano.");
        }
    }

    private void refund(Order order) {
        close(order, () -> {
            pay(order.customer(), order.price());
            listener.refunded(order);
        }, () -> { });
    }

    /**
     * Lo borra y, si lo borró, hace {@code won}.
     *
     * @param lost si otro lo cerró antes o la base falló
     */
    private void close(Order order, Runnable won, Runnable lost) {
        if (!busy.add(order.id())) {
            return; // ya se está escribiendo o cerrando
        }
        when(store.close(order.id()), (closed, error) -> {
            busy.remove(order.id());
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo cerrar un pedido: se intentará otra vez", error);
                paused = clock.getAsLong() + RETRY;
                lost.run();
                return;
            }
            orders.remove(order.id());
            (closed ? won : lost).run();
        });
    }

    // ---- entregar

    private Optional<Station> pantry(Restaurant r) {
        World world = Bukkit.getWorld(r.place().world());
        if (world == null || !stations.knows(world, r.place().x(), r.place().z())) {
            return Optional.empty();
        }
        return stations.at(world.getBlockAt(r.place().x(), r.place().y(), r.place().z())).filter(s -> !s.locked());
    }

    /** La rompieron, o hay otra cosa en su sitio. */
    private boolean gone(Restaurant r) {
        World world = Bukkit.getWorld(r.place().world());
        return world != null && stations.knows(world, r.place().x(), r.place().z())
                && stations.at(world.getBlockAt(r.place().x(), r.place().y(), r.place().z()))
                .filter(s -> s.locked() || s.state().kind() == StationKind.PANTRY && s.state().owner().equals(r.owner())).isEmpty();
    }

    public void tick() {
        if (!loaded || clock.getAsLong() < paused) {
            return;
        }
        List.copyOf(restaurants.values()).stream().filter(this::gone).forEach(this::remove);
        long now = clock.getAsLong();
        for (Order order : List.copyOf(orders.values())) {
            if (busy.contains(order.id())) {
                continue;
            }
            Restaurant restaurant = restaurants.get(order.restaurant());
            if (restaurant == null || now - order.made() >= rules().expire()) {
                refund(order);
            } else {
                serve(restaurant, order);
            }
        }
    }

    /** Si el plato está hecho y el cliente está en el local, se lo lleva y el dueño cobra. */
    private void serve(Restaurant restaurant, Order order) {
        Player customer = Bukkit.getPlayer(order.customer());
        if (customer == null || !inside(restaurant, customer.getLocation()) || customer.getInventory().firstEmpty() < 0) {
            return;
        }
        Station pantry = pantry(restaurant).orElse(null);
        ItemStack dish = pantry == null ? null : stations.takeOne(pantry, ItemRef.own(order.dish())).orElse(null);
        if (dish == null) {
            return;
        }
        // El plato ya no está en la despensa: nadie más lo puede vender mientras responde la base.
        close(order, () -> {
            Player there = Bukkit.getPlayer(order.customer());
            if (there == null) { // se fue mientras respondía
                stations.putBack(pantry, dish);
                pay(order.customer(), order.price());
                return;
            }
            pay(restaurant.owner(), order.price());
            there.getInventory().addItem(dish).values().forEach(rest -> there.getWorld().dropItemNaturally(there.getLocation(), rest));
            listener.served(restaurant, order);
        }, () -> stations.putBack(pantry, dish));
    }

    /** Se apaga: espera a lo que la base tenía a medias y lo termina, para no dejar dinero ni platos en el aire. */
    public void close() {
        for (int i = 0; i < 5 && !writing.isEmpty(); i++) { // una respuesta puede pedir otra: una devolución
            try {
                CompletableFuture.allOf(writing.toArray(CompletableFuture[]::new)).get(2, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                // lo atiende su respuesta
            } catch (InterruptedException | TimeoutException e) {
                LOG.log(Level.WARNING, "Al apagar, la base no respondió a algún pedido de un restaurante", e);
            }
            drain();
        }
    }
}
