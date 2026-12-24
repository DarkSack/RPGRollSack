package com.sack.rpgroll.utilities.machine;

import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Las cuentas de encantar y desencantar: las reglas del yunque, sin bajar nunca lo que el ítem ya tiene. */
final class EnchantMath {
    /** Cómo queda el ítem y cuántos puntos de experiencia cuesta. */
    record Result(Map<String, Integer> enchants, long points) { }

    private EnchantMath() {
    }

    /**
     * El libro sobre el ítem: solo lo permitido, lo que el ítem admite y lo que no choca con lo que ya lleva. El mismo nivel
     * sube uno, hasta el máximo del juego.
     *
     * @param item los encantamientos de {@code target}
     * @return null si el libro no aporta nada
     */
    static Result apply(Map<String, Integer> item, Map<String, Integer> book, Predicate<String> allowed, Gear gear,
                        ItemStack target, int pointsPerLevel) {
        Map<String, Integer> out = new LinkedHashMap<>(item);
        long points = 0;
        for (Map.Entry<String, Integer> e : book.entrySet()) {
            String k = e.getKey();
            if (!allowed.test(k) || gear.cursed(k) || !gear.fits(k, target)
                    || out.keySet().stream().anyMatch(o -> !o.equals(k) && gear.conflicts(k, o))) continue;
            int now = out.getOrDefault(k, 0);
            int level = Math.min(e.getValue() == now ? now + 1 : e.getValue(), gear.max(k));
            if (level <= now) continue;
            out.put(k, level);
            points += cost(k, level, gear, pointsPerLevel);
        }
        return points == 0 && out.equals(item) ? null : new Result(out, points);
    }

    /** Lo que cuesta quitarlo: la mitad de ponerlo, hacia arriba. */
    static long removal(String enchant, int level, Gear gear, int pointsPerLevel) {
        return (cost(enchant, level, gear, pointsPerLevel) + 1) / 2;
    }

    private static long cost(String enchant, int level, Gear gear, int pointsPerLevel) {
        return (long) level * pointsPerLevel * (gear.treasure(enchant) ? 2 : 1);
    }
}
