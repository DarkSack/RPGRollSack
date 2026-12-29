package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;

import java.util.List;
import java.util.UUID;

/**
 * La tanda en marcha. Lleva su resultado desde que empieza: si una recarga cambia o quita la receta, acaba igual.
 *
 * @param by    quien la encargó; null en una que empezó antes de la 0.6.0
 * @param spent lo gastado, que es lo que se recupera si se rompe la estación a medias
 * @param total ticks que cuesta
 * @param done  ticks hechos
 * @param ticket el pedido en cadena del que es, o null
 */
public record Running<S>(String recipe, UUID by, Hand hand, List<S> spent, List<S> outputs, int total, int done, Heat heat,
        Ticket ticket) {

    public Running {
        spent = List.copyOf(spent);
        outputs = List.copyOf(outputs);
    }

    public Running(String recipe, UUID by, Hand hand, List<S> spent, List<S> outputs, int total, int done, Heat heat) {
        this(recipe, by, hand, spent, outputs, total, done, heat, null);
    }

    Running<S> at(int newDone) {
        return new Running<>(recipe, by, hand, spent, outputs, total, newDone, heat, ticket);
    }
}
