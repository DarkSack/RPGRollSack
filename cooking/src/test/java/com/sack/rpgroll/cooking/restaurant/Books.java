package com.sack.rpgroll.cooking.restaurant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Una base en memoria que puede tardar o fallar. */
public final class Books implements RestaurantStore {

    public final Map<UUID, Restaurant> restaurants = new LinkedHashMap<>();
    public final Map<UUID, Order> orders = new LinkedHashMap<>();
    public final List<Runnable> waiting = new ArrayList<>();
    public boolean slow;
    public boolean broken;

    private <T> CompletableFuture<T> does(Supplier<T> work) {
        CompletableFuture<T> future = new CompletableFuture<>();
        Runnable run = () -> {
            if (broken) {
                future.completeExceptionally(new IllegalStateException("rota"));
            } else {
                future.complete(work.get());
            }
        };
        if (slow) {
            waiting.add(run);
        } else {
            run.run();
        }
        return future;
    }

    /** Responde a todo lo que esperaba. */
    public void answer() {
        List<Runnable> now = List.copyOf(waiting);
        waiting.clear();
        now.forEach(Runnable::run);
    }

    @Override
    public CompletableFuture<Loaded> load() {
        return does(() -> new Loaded(restaurants.values().stream().map(Restaurant::copy).toList(), List.copyOf(orders.values())));
    }

    @Override
    public CompletableFuture<Void> save(Restaurant restaurant) {
        return does(() -> {
            restaurants.put(restaurant.id(), restaurant);
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> delete(UUID restaurant) {
        return does(() -> {
            restaurants.remove(restaurant);
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> add(Order order) {
        return does(() -> {
            orders.put(order.id(), order);
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> close(UUID order) {
        return does(() -> orders.remove(order) != null);
    }
}
