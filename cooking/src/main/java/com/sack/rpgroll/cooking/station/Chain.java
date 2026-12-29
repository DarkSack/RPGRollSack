package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.ItemRef;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Un pedido de «Preparar todo»: lo que falta por repartir y lo que ya tiene apartado. Los ingredientes salen de la cocina al
 * encargarlo y no vuelven a ella hasta que acaba: por eso dos pedidos nunca cuentan con lo mismo.
 */
public final class Chain<S> {

    /** Una receta de la cadena. */
    public static final class Step {
        private final String recipe;
        private final Hand hand;
        private final int total;
        private final List<Map<ItemRef, Integer>> left;

        /** @param left lo que gasta cada tanda que aún no ha salido hacia una estación */
        Step(String recipe, Hand hand, int total, List<Map<ItemRef, Integer>> left) {
            this.recipe = recipe;
            this.hand = hand;
            this.total = total;
            this.left = new ArrayList<>(left);
        }

        public String recipe() {
            return recipe;
        }

        Hand hand() {
            return hand;
        }

        /** Las tandas que pide el pedido entero. */
        public int total() {
            return total;
        }

        public List<Map<ItemRef, Integer>> left() {
            return Collections.unmodifiableList(left);
        }
    }

    /** La posición de una estación de la cocina en la que se puede cocinar este pedido. */
    record Spot(int x, int y, int z) {
    }

    private final UUID id;
    private final UUID by;
    private final String recipe;
    private final int batches;
    private final List<Step> steps;
    private final List<Spot> spots;
    private final List<S> pool;
    private boolean closing;

    /**
     * @param recipe  la del plato pedido
     * @param batches cuántas tandas de él
     * @param steps   en orden de cocina
     */
    Chain(UUID id, UUID by, String recipe, int batches, List<Step> steps, List<Spot> spots, List<S> pool, boolean closing) {
        this.id = id;
        this.by = by;
        this.recipe = recipe;
        this.batches = batches;
        this.steps = List.copyOf(steps);
        this.spots = List.copyOf(spots);
        this.pool = new ArrayList<>(pool);
        this.closing = closing;
    }

    public UUID id() {
        return id;
    }

    public UUID by() {
        return by;
    }

    public String recipe() {
        return recipe;
    }

    public int batches() {
        return batches;
    }

    public List<Step> steps() {
        return steps;
    }

    List<Spot> spots() {
        return spots;
    }

    /** Lo apartado que ahora no está en ninguna estación. */
    public List<S> pool() {
        return Collections.unmodifiableList(pool);
    }

    /** Ya no reparte: solo queda dejar en la despensa lo que tiene. */
    public boolean closing() {
        return closing;
    }

    void close() {
        closing = true;
        steps.forEach(step -> step.left.clear());
    }

    List<S> items() {
        return pool;
    }

    Map<ItemRef, Integer> send(Step step) {
        return step.left.removeFirst();
    }

    /** Una tanda que no llegó a cocinarse: hay que volver a mandarla. */
    void again(String recipe, Map<ItemRef, Integer> batch) {
        steps.stream().filter(step -> !closing && step.recipe.equals(recipe)).findFirst().ifPresent(step -> step.left.addFirst(batch));
    }
}
