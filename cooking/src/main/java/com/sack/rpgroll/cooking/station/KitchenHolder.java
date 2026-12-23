package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Problem;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** La cocina vigente. Recargar la cambia entera, o no la cambia. */
public final class KitchenHolder implements Supplier<Kitchen> {

    private Kitchen current;

    @Override
    public Kitchen get() {
        return current;
    }

    /**
     * Pone la nueva, salvo que haya un YAML que no se puede leer y ya hubiera otra: sin las recetas de ese archivo, los
     * pedidos en cola se devolverían por un despiste al escribir.
     *
     * @param keep si la de antes vale: la que se leyó antes de que los demás módulos dieran sus ítems, no
     * @return los problemas de lo que se leyó, se use o no
     */
    public List<Problem> load(ContentRegistry read, Function<ContentRegistry, Kitchen> build, boolean keep) {
        if (!keep || current == null || read.problems().stream().noneMatch(Problem::unreadable)) {
            current = build.apply(read);
        }
        return read.problems();
    }
}
