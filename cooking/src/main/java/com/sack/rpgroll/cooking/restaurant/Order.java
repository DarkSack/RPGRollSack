package com.sack.rpgroll.cooking.restaurant;

import java.util.UUID;

/**
 * Un plato pedido y pagado. El dinero no es de nadie hasta que se entrega o se devuelve.
 *
 * @param price lo que pagó
 * @param made  cuándo, en milisegundos
 */
public record Order(UUID id, UUID restaurant, UUID customer, String dish, double price, long made) {
}
