package com.sack.rpgroll.cooking.restaurant;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Una despensa que vende. Lo cambia {@link RestaurantService}; los menús solo lo leen. */
public final class Restaurant {

    /** Dónde está su despensa. */
    public record Place(UUID world, int x, int y, int z) {
    }

    private final UUID id;
    private final UUID owner;
    private final Place place;
    private final Map<String, Double> card;
    String name;
    boolean serving;

    /** @param card el precio de cada plato, por su id, en el orden en que se añadieron */
    public Restaurant(UUID id, UUID owner, String name, Place place, boolean serving, Map<String, Double> card) {
        this.id = id;
        this.owner = owner;
        this.name = name;
        this.place = place;
        this.serving = serving;
        this.card = new LinkedHashMap<>(card);
    }

    public UUID id() {
        return id;
    }

    public UUID owner() {
        return owner;
    }

    public String name() {
        return name;
    }

    public Place place() {
        return place;
    }

    /** Admite pedidos. */
    public boolean serving() {
        return serving;
    }

    public Map<String, Double> card() {
        return Collections.unmodifiableMap(card);
    }

    void price(String dish, Double price) {
        if (price == null) {
            card.remove(dish);
        } else {
            card.put(dish, price);
        }
    }

    Restaurant copy() {
        return new Restaurant(id, owner, name, place, serving, card);
    }
}
