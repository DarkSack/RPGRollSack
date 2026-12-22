package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.stall.Shops;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Tiendas de Economy en memoria. */
public final class FakeShops implements Shops {

    public final Map<UUID, Shop> shops = new LinkedHashMap<>();
    /** Falso = Economy no está o se está recargando. */
    public boolean ready = true;
    /** Lo que se pidió comprar: «pan 8 a 5.0». */
    public final List<String> bought = new ArrayList<>();
    /** Lo que contesta a cada compra. */
    public Result answer = Result.SUCCESS;

    public UUID add(UUID owner, String name, Line... lines) {
        UUID id = UUID.randomUUID();
        shops.put(id, new Shop(id, owner, name, true, List.of(lines)));
        return id;
    }

    public void rename(UUID id, String name) {
        shops.computeIfPresent(id, (k, s) -> new Shop(id, s.owner(), name, s.open(), s.lines()));
    }

    /** Cambia lo que vende. */
    public void set(UUID id, Line... lines) {
        shops.computeIfPresent(id, (k, s) -> new Shop(id, s.owner(), s.name(), s.open(), List.of(lines)));
    }

    public void close(UUID id) {
        shops.computeIfPresent(id, (k, s) -> new Shop(id, s.owner(), s.name(), false, s.lines()));
    }

    @Override
    public boolean ready() {
        return ready;
    }

    @Override
    public List<Shop> of(UUID owner) {
        return ready ? shops.values().stream().filter(s -> s.owner().equals(owner)).toList() : List.of();
    }

    @Override
    public Optional<Shop> shop(UUID id) {
        return ready ? Optional.ofNullable(shops.get(id)) : Optional.empty();
    }

    @Override
    public String price(UUID shop, double amount) {
        return amount + " G";
    }

    @Override
    public int restock(UUID shop, List<ItemStack> goods, int max) {
        return 0;
    }

    @Override
    public Result buy(Player buyer, UUID shop, Object line, double seen, int quantity) {
        bought.add(line + " " + quantity + " a " + seen);
        return answer;
    }
}
