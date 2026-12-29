package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.model.Specialty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Lo que ha cocinado un jugador. */
public final class Chef {

    /**
     * Lo que lleva hecho de una cosa.
     *
     * @param cooked tandas
     * @param best   la mejor calidad que le ha salido, por su posición
     */
    public record Dish(int cooked, int best) {
        static final Dish NONE = new Dish(0, 0);
    }

    public long xp;
    /** Lo último que cocinó, lo más nuevo al final. */
    public final List<String> recent = new ArrayList<>();
    /** Por el id de lo que sale. */
    public final Map<String, Dish> dishes = new HashMap<>();
    /** Null si aún no eligió. */
    public Specialty specialty;
    /** Las recetas que abrió leyendo su página. */
    public final Set<String> learned = new HashSet<>();

    public Dish dish(String id) {
        return dishes.getOrDefault(id, Dish.NONE);
    }

    /** Otra igual, para escribirla mientras esta sigue cambiando. */
    Chef copy() {
        Chef out = new Chef();
        out.xp = xp;
        out.recent.addAll(recent);
        out.dishes.putAll(dishes);
        out.specialty = specialty;
        out.learned.addAll(learned);
        return out;
    }

    /** @param remembered cuántas de las últimas se recuerdan */
    void cooked(String id, int quality, long gained, int remembered) {
        learned(id, gained, remembered);
        dishes.merge(id, new Dish(1, quality), (a, b) -> new Dish(a.cooked() + 1, Math.max(a.best(), b.best())));
    }

    /** Solo la experiencia, sin apuntarle el plato. */
    void learned(String id, long gained, int remembered) {
        xp += gained;
        recent.add(id);
        while (recent.size() > remembered) {
            recent.removeFirst();
        }
    }
}
