package com.sack.rpgroll.cooking.restaurant;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Donde se guardan los restaurantes y lo que se les ha pagado. Los futuros acaban en cualquier hilo. */
public interface RestaurantStore {

    record Loaded(List<Restaurant> restaurants, List<Order> orders) {
    }

    CompletableFuture<Loaded> load();

    /** Nuevo o cambiado, con su carta entera. */
    CompletableFuture<Void> save(Restaurant restaurant);

    /** Sus pedidos no: esos se cierran uno por uno. */
    CompletableFuture<Void> delete(UUID restaurant);

    CompletableFuture<Void> add(Order order);

    /** Quita ese pedido. @return si lo quitó esta vez: solo entonces se paga o se devuelve */
    CompletableFuture<Boolean> close(UUID order);
}
