package com.sack.rpgroll.traders.stall;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Las tiendas de jugador de RPGRoll-Economy, sin nombrar sus clases. */
public interface Shops {

    /**
     * @param handle la línea de verdad, para comprarla
     * @param stock  -1 = sin límite
     */
    record Line(Object handle, ItemStack item, String name, double price, int stock) {
    }

    record Shop(UUID id, UUID owner, String name, boolean open, List<Line> lines) {
    }

    enum Result { SUCCESS, CLOSED, GONE, OUT_OF_STOCK, NO_MONEY, FULL, SELLER_UNAVAILABLE, PRICE_CHANGED }

    /** Sin RPGRoll-Economy, o mientras arranca. */
    Shops NONE = new Shops() {
        @Override
        public boolean ready() {
            return false;
        }

        @Override
        public List<Shop> of(UUID owner) {
            return List.of();
        }

        @Override
        public Optional<Shop> shop(UUID id) {
            return Optional.empty();
        }

        @Override
        public String price(UUID shop, double amount) {
            return "";
        }

        @Override
        public Result buy(Player buyer, UUID shop, Object line, double seen, int quantity) {
            return Result.GONE;
        }

        @Override
        public int restock(UUID shop, List<ItemStack> goods, int max) {
            return 0;
        }
    };

    /** ¿Responde Economy? Si no, que una tienda no salga no quiere decir que se haya borrado. */
    boolean ready();

    List<Shop> of(UUID owner);

    Optional<Shop> shop(UUID id);

    /** El importe con la moneda de esa tienda. */
    String price(UUID shop, double amount);

    /**
     * @param line el {@link Line#handle()} de la línea
     * @param seen el precio por unidad que vio el comprador: si ahora es mayor, no se cobra; si es menor, se cobra el menor
     */
    Result buy(Player buyer, UUID shop, Object line, double seen, int quantity);

    /**
     * Pasa a la tienda, quitándolo de {@code goods}, lo que ya tiene línea en ella. Abierta o cerrada.
     *
     * @param max hasta cuántas unidades se llena cada línea
     * @return las unidades que pasaron
     */
    int restock(UUID shop, List<ItemStack> goods, int max);
}
