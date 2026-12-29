package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Way.Kind;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Cómo se hace un pedido.
 *
 * @param steps  de las piezas al final: uno solo gasta lo que dan los de antes
 * @param spends lo que sale del almacén
 * @param spare  lo que sobra al acabar, sin contar lo pedido
 */
public record Plan(String key, long amount, Verdict verdict, List<Step> steps, Map<String, Long> spends, Map<String, Long> missing,
                   Map<String, Long> spare, long energy) {
    /** CANNOT: nadie en la red sabe hacerlo. TOO_BIG: el cálculo pasó su tope. */
    public enum Verdict { OK, MISSING, CANNOT, TOO_BIG }

    /** @param keys lo que gasta de verdad, en el orden de {@link Way#needs()} */
    public record Step(String way, long times, List<String> keys) {}

    static Plan none(String key, long amount, Verdict why) {
        return new Plan(key, amount, why, List.of(), Map.of(), Map.of(), Map.of(), 0);
    }

    /**
     * Cuánto tarda, más o menos: lo que tarde quien más trabajo tiene.
     *
     * @param speed operaciones a la vez entre todas las máquinas de ese id
     * @param perSecond las fabricaciones del procesador
     */
    public long seconds(Ways ways, ToDoubleFunction<String> speed, int perSecond) {
        Map<String, Double> work = new HashMap<>();
        double own = 0;
        for (Step s : steps) {
            Way w = ways.byId(s.way()).orElse(null);
            if (w == null) continue;
            if (w.kind() == Kind.MACHINE) work.merge(w.station(), s.times() * (double) w.ticks() / 20, Double::sum);
            else own += (double) s.times() / perSecond;
        }
        double most = own;
        for (Map.Entry<String, Double> e : work.entrySet()) most = Math.max(most, e.getValue() / Math.max(1, speed.applyAsDouble(e.getKey())));
        return Math.max(1, (long) Math.ceil(most));
    }
}
