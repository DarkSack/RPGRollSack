package com.sack.rpgroll.cooking.station;

import java.util.List;
import java.util.UUID;

/**
 * Tandas en espera de una receta, con los ingredientes ya retirados a quien las pidió.
 *
 * @param recipe  id de la receta; vacío si solo queda devolver lo que hay
 * @param hand    lo que aporta quien la pidió
 * @param batches lo retirado, por tanda
 * @param ticket  el pedido en cadena del que es, o null
 */
public record Order<S>(String recipe, UUID by, Hand hand, List<List<S>> batches, Ticket ticket) {

    /** El «id» de lo que ya no se va a cocinar y espera sitio en las salidas. */
    public static final String REFUND = "";

    public Order {
        batches = batches.stream().map(List::copyOf).toList();
    }

    public Order(String recipe, UUID by, Hand hand, List<List<S>> batches) {
        this(recipe, by, hand, batches, null);
    }

    public boolean isRefund() {
        return recipe.equals(REFUND);
    }

    List<S> items() {
        return batches.stream().flatMap(List::stream).toList();
    }

    /** Lo mismo sin su primera tanda, o null si era la última. */
    Order<S> rest() {
        return batches.size() < 2 ? null : new Order<>(recipe, by, hand, batches.subList(1, batches.size()), ticket);
    }
}
