package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Las reglas de una estación, sin Bukkit: la cola, lo que gasta cada tanda, el tiempo y las salidas. */
public final class StationLogic {

    public enum Result { OK, QUEUE_FULL, NO_UTENSIL }

    /** {@code LATER}: la despensa del pedido no está cargada. {@code NOBODY}: ese pedido ya no existe. */
    public enum Delivery { DONE, LATER, NOBODY }

    /** Lo que la estación necesita de fuera: su sitio, las recetas y los ítems. */
    public interface Env<S> {

        /** El calor que le llega de abajo. */
        Heat heat();

        /** Le da el sol. */
        boolean sun();

        Optional<Recipe> recipe(String id);

        /** Si eso retirado es justo lo que cuesta ahora una tanda. */
        boolean pays(Recipe recipe, List<S> batch);

        /**
         * El resultado de una tanda, con su subproducto.
         *
         * @param batch   lo que gasta
         * @param utensil el que hay puesto, o null
         */
        List<S> outputsOf(Recipe recipe, List<S> batch, S utensil, Hand hand);

        /** Los recipientes vacíos que deja ese montón al gastarse, o null. */
        S vesselOf(S item);

        boolean isUtensil(S item, String utensil);

        /** Lo que divide el tiempo de una receta. */
        double speed(S utensil);

        /** El utensilio con un uso menos, o null si se rompe. */
        S wear(S utensil);

        int amount(S item);

        /** Una copia con esa cantidad. */
        S withAmount(S item, int amount);

        int maxStack(S item);

        boolean similar(S a, S b);

        /** Esa tanda ya está en las salidas, o en el pedido en cadena del que es. */
        void finished(Running<S> running);

        /** Lleva a su pedido en cadena lo que salió de una tanda. */
        default Delivery deliver(Ticket ticket, List<S> made) {
            return Delivery.NOBODY;
        }

        /** Devuelve a su pedido en cadena una tanda que no se va a cocinar aquí. */
        default Delivery giveBack(Ticket ticket, String recipe, List<S> batch) {
            return Delivery.NOBODY;
        }
    }

    private StationLogic() {
    }

    public static <S> Result enqueue(StationState<S> state, Recipe recipe, UUID by, Hand hand, List<List<S>> batches, Env<S> env) {
        Result result = check(state, recipe, env);
        if (result == Result.OK) {
            state.add(new Order<>(recipe.id(), by, hand, batches));
        }
        return result;
    }

    /** Si admitiría un pedido de esa receta. */
    public static <S> Result check(StationState<S> state, Recipe recipe, Env<S> env) {
        if (state.queue().size() >= StationState.QUEUE) {
            return Result.QUEUE_FULL;
        }
        return hasUtensil(state, recipe, env) ? Result.OK : Result.NO_UTENSIL;
    }

    /** Lo que le falta a la estación para seguir. */
    public enum Wait { UTENSIL, WATER, MILK, FUEL, HEAT, SPACE }

    /** Por qué está parada; vacío si cocina o no tiene nada que hacer. */
    public static <S> Optional<Wait> waiting(StationState<S> state, Env<S> env) {
        Running<S> running = state.running();
        if (running != null) {
            return running.done() >= running.total() ? Optional.of(Wait.SPACE)
                    : state.kind().burnsFuel() && state.fuel() <= 0 ? Optional.of(Wait.FUEL)
                    : env.heat().reaches(running.heat()) ? Optional.empty() : Optional.of(Wait.HEAT);
        }
        if (state.queue().isEmpty()) {
            return Optional.empty();
        }
        // Sin su receta, el pedido solo espera sitio para devolverse.
        return wanted(state, env).map(r -> lacks(state, r, env)).orElse(Optional.of(Wait.SPACE))
                .or(() -> Optional.of(Wait.SPACE));
    }

    /** La receta del primer pedido, si aún se hace aquí y cuesta lo que ya se retiró. */
    private static <S> Optional<Recipe> wanted(StationState<S> state, Env<S> env) {
        Order<S> head = state.queue().getFirst();
        return head.isRefund() ? Optional.empty() : env.recipe(head.recipe())
                .filter(r -> r.station() == state.kind() && env.pays(r, head.batches().getFirst()));
    }

    /** Lo que le falta a esa receta para empezar, sin mirar si su resultado tiene sitio. */
    private static <S> Optional<Wait> lacks(StationState<S> state, Recipe recipe, Env<S> env) {
        return Optional.ofNullable(!hasUtensil(state, recipe, env) ? Wait.UTENSIL
                : state.water() < recipe.water() ? Wait.WATER
                : state.milk() < recipe.milk() ? Wait.MILK
                : state.kind().burnsFuel() && state.fuel() <= 0 ? Wait.FUEL
                : !env.heat().reaches(recipe.heat()) ? Wait.HEAT : null);
    }

    /**
     * Deja pasar {@code ticks}. Avanzar mucho de una vez da lo mismo que hacerlo poco a poco.
     *
     * @return si algo cambió
     */
    public static <S> boolean advance(StationState<S> state, long ticks, Env<S> env) {
        boolean changed = false;
        long left = ticks;
        while (true) {
            if (state.running() == null) {
                if (!refund(state, env) && !start(state, env)) {
                    return changed;
                }
                changed = true;
                continue;
            }
            long spent = cook(state, left, env);
            left -= spent;
            changed |= spent > 0;
            Running<S> running = state.running();
            if (running.done() < running.total()) {
                return changed;
            }
            Delivery sent = running.ticket() == null ? Delivery.NOBODY : env.deliver(running.ticket(), running.outputs());
            if (sent == Delivery.LATER || sent == Delivery.NOBODY && !store(state, running.outputs(), env)) {
                return changed;
            }
            state.running(null);
            env.finished(running);
            changed = true;
        }
    }

    /** Saca un resultado; null si no hay nada ahí o si la estación cambió desde que se vio. */
    public static <S> S take(StationState<S> state, int slot, long revision) {
        if (revision != state.revision() || slot < 0 || slot >= state.outputs().size() || state.outputs().get(slot) == null) {
            return null;
        }
        S item = state.outputs().get(slot);
        state.output(slot, null);
        return item;
    }

    /**
     * Cancela lo que aún no ha empezado de un pedido.
     *
     * @param give entrega un montón y devuelve lo que no cupo, o null; eso pasa a las salidas o espera en la cola
     */
    public static <S> boolean cancel(StationState<S> state, int order, UnaryOperator<S> give, Env<S> env) {
        if (order < 0 || order >= state.queue().size()) {
            return false;
        }
        Order<S> cancelled = state.queue().get(order);
        List<S> left = new ArrayList<>();
        for (S item : cancelled.items()) {
            S rest = give.apply(item);
            if (rest != null) {
                left.add(rest);
            }
        }
        putBack(state, order, cancelled.by(), left, env);
        return true;
    }

    /** Está cocinando de verdad: hay una tanda en marcha y nada la detiene. */
    public static <S> boolean cooking(StationState<S> state, Heat heat) {
        return state.running() != null && state.running().done() < state.running().total()
                && heat.reaches(state.running().heat()) && (!state.kind().burnsFuel() || state.fuel() > 0);
    }

    /** Lleva a las salidas el primer pedido si ya no se puede cocinar; dice si cambió algo. */
    private static <S> boolean refund(StationState<S> state, Env<S> env) {
        if (state.queue().isEmpty()) {
            return false;
        }
        Order<S> head = state.queue().getFirst();
        if (wanted(state, env).isPresent()) {
            return false;
        }
        if (head.ticket() != null) {
            Delivery sent = env.giveBack(head.ticket(), head.recipe(), head.items());
            if (sent == Delivery.DONE) {
                state.order(0, null);
            }
            if (sent != Delivery.NOBODY) {
                return sent == Delivery.DONE;
            }
        }
        if (head.isRefund() && !fitsAny(state, head.items(), env)) {
            return false;
        }
        putBack(state, 0, head.by(), head.items(), env);
        return true;
    }

    private static <S> boolean fitsAny(StationState<S> state, List<S> items, Env<S> env) {
        return items.stream().anyMatch(item -> {
            S rest = add(new ArrayList<>(state.outputs()), item, env);
            return rest == null || env.amount(rest) < env.amount(item);
        });
    }

    /** Guarda en las salidas lo que quepa y deja el resto en esa posición de la cola, solo para devolver. */
    private static <S> void putBack(StationState<S> state, int order, UUID by, List<S> items, Env<S> env) {
        List<S> slots = new ArrayList<>(state.outputs());
        List<S> left = new ArrayList<>();
        for (S item : items) {
            S rest = add(slots, item, env);
            if (rest != null) {
                left.add(rest);
            }
        }
        write(state, slots);
        state.order(order, left.isEmpty() ? null : new Order<>(Order.REFUND, by, Hand.NONE, List.of(left)));
    }

    /** Empieza la primera tanda de la cola si hay de todo y su resultado tiene sitio; solo entonces gasta. */
    private static <S> boolean start(StationState<S> state, Env<S> env) {
        if (state.queue().isEmpty()) {
            return false;
        }
        Order<S> order = state.queue().getFirst();
        Recipe recipe = wanted(state, env).orElse(null);
        if (recipe == null || lacks(state, recipe, env).isPresent()) {
            return false;
        }
        List<S> outputs = results(recipe, order.batches().getFirst(), state.utensil(), order.hand(), env);
        if (!fits(state, outputs, env)) {
            return false;
        }
        double speed = order.hand().speed();
        if (recipe.utensil() != null) {
            speed *= env.speed(state.utensil());
            state.utensil(env.wear(state.utensil()));
        }
        state.water(state.water() - recipe.water());
        state.milk(state.milk() - recipe.milk());
        state.order(0, order.rest());
        state.running(new Running<>(recipe.id(), order.by(), order.hand(), order.batches().getFirst(), outputs,
                Math.max(1, (int) Math.ceil(recipe.ticks() / speed)), 0, recipe.heat(), order.ticket()));
        return true;
    }

    /** Lo que sale de una tanda, con los recipientes que deja lo que gasta. */
    static <S> List<S> results(Recipe recipe, List<S> batch, S utensil, Hand hand, Env<S> env) {
        List<S> out = new ArrayList<>(env.outputsOf(recipe, batch, utensil, hand));
        for (S item : batch) {
            S vessel = env.vesselOf(item);
            if (vessel != null) {
                out.add(vessel);
            }
        }
        return out;
    }

    /** Avanza la tanda en marcha y devuelve los ticks que ha usado. */
    private static <S> long cook(StationState<S> state, long ticks, Env<S> env) {
        Running<S> running = state.running();
        int missing = running.total() - running.done();
        if (missing <= 0 || !env.heat().reaches(running.heat())) {
            return 0;
        }
        int rate = state.kind() == StationKind.EVAPORATOR && (env.sun() || env.heat() != Heat.NONE) ? 2 : 1;
        long spent = Math.min(ticks, Math.ceilDiv(missing, rate));
        if (state.kind().burnsFuel()) {
            spent = Math.min(spent, state.fuel());
            state.burn((int) spent);
        }
        state.progress((int) Math.min(running.total(), running.done() + spent * rate));
        return spent;
    }

    private static <S> boolean hasUtensil(StationState<S> state, Recipe recipe, Env<S> env) {
        return recipe.utensil() == null || state.utensil() != null && env.isUtensil(state.utensil(), recipe.utensil());
    }

    private static <S> boolean fits(StationState<S> state, List<S> items, Env<S> env) {
        List<S> slots = new ArrayList<>(state.outputs());
        return items.stream().allMatch(item -> add(slots, item, env) == null);
    }

    /** Guarda en las baldas lo que quepa y devuelve el resto, o null. */
    static <S> S put(StationState<S> state, S item, Env<S> env) {
        List<S> slots = new ArrayList<>(state.outputs());
        S rest = add(slots, item, env);
        write(state, slots);
        return rest;
    }

    /** Guarda todo o nada. */
    private static <S> boolean store(StationState<S> state, List<S> items, Env<S> env) {
        if (!fits(state, items, env)) {
            return false;
        }
        List<S> slots = new ArrayList<>(state.outputs());
        items.forEach(item -> add(slots, item, env));
        write(state, slots);
        return true;
    }

    private static <S> void write(StationState<S> state, List<S> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i) != state.outputs().get(i)) {
                state.output(i, slots.get(i));
            }
        }
    }

    /** Reparte un montón, primero sobre los iguales y luego en los vacíos; devuelve lo que no cupo, o null. */
    private static <S> S add(List<S> slots, S item, Env<S> env) {
        int left = env.amount(item);
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < slots.size() && left > 0; i++) {
                S there = slots.get(i);
                if (empty != (there == null) || there != null && !env.similar(there, item)) {
                    continue;
                }
                int had = there == null ? 0 : env.amount(there);
                int n = Math.min(left, env.maxStack(item) - had);
                if (n > 0) {
                    slots.set(i, env.withAmount(item, had + n));
                    left -= n;
                }
            }
        }
        return left == 0 ? null : env.withAmount(item, left);
    }
}
