package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;

import java.util.List;

/**
 * La tanda en marcha. Lleva su resultado desde que empieza: si una recarga cambia o quita la receta, acaba igual.
 *
 * @param spent lo gastado, que es lo que se recupera si se rompe la estación a medias
 * @param total ticks que cuesta
 * @param done  ticks hechos
 */
public record Running<S>(String recipe, List<S> spent, List<S> outputs, int total, int done, Heat heat) {

    public Running {
        spent = List.copyOf(spent);
        outputs = List.copyOf(outputs);
    }

    Running<S> at(int newDone) {
        return new Running<>(recipe, spent, outputs, total, newDone, heat);
    }
}
