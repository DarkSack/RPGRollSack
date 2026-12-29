package com.sack.rpgroll.cooking.chef;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/**
 * progression.yml: cuánto se gana cocinando y cuánto cuesta subir.
 *
 * @param first   experiencia del nivel 1 al 2
 * @param more    lo que pide de más cada nivel siguiente
 * @param prep    la de una preparación
 * @param dish    la de algo que se come
 * @param step    la de cada paso que tiene detrás; un plato, el doble
 * @param last    cuántas de las últimas tandas se miran para ver si repite
 * @param floor   lo menos que se gana repitiendo, de 0 a 1
 * @param mastery tandas de un plato que pide cada rango
 * @param locks   si hay recetas cerradas; si no, todo está abierto
 * @param specialtyLevel el que hace falta para especializarse
 * @param specialtyCost  lo que cuesta cambiar de especialidad; la primera es gratis
 */
public record ChefRules(int first, int more, int prep, int dish, int step, int last, double floor, List<Integer> mastery, boolean locks,
        int specialtyLevel, double specialtyCost) {

    public static final int MAX_LEVEL = 50;
    public static final int RANKS = 5;
    private static final List<Integer> MASTERY = List.of(5, 15, 40, 100, 200);
    /** Repitiendo tres de cada cuatro ya se gana lo mínimo. */
    private static final double REPEATED = 0.75;

    public static ChefRules read(ConfigurationSection config) {
        List<Integer> mastery = config.getIntegerList("mastery");
        boolean good = mastery.size() == RANKS && mastery.getFirst() > 0 && mastery.stream().sorted().distinct().toList().equals(mastery);
        return new ChefRules(at(config, "level.first", 50, 1), at(config, "level.more", 12, 0), at(config, "xp.prep", 2, 0),
                at(config, "xp.dish", 5, 0), at(config, "xp.step", 1, 0), Math.min(100, at(config, "repeat.last", 20, 1)),
                Math.clamp(config.getDouble("repeat.floor", 0.25), 0, 1), good ? mastery : MASTERY,
                config.getBoolean("locks", true), Math.clamp(config.getInt("specialty.level", 15), 1, MAX_LEVEL),
                Math.max(0, config.getDouble("specialty.change-cost", 5000)));
    }

    private static int at(ConfigurationSection config, String key, int normal, int min) {
        return Math.clamp(config.getInt(key, normal), min, 1_000_000);
    }

    /** De 1 a 50. */
    public int level(long xp) {
        int level = 1;
        while (level < MAX_LEVEL && xp >= total(level + 1)) {
            level++;
        }
        return level;
    }

    /** La que hay que juntar para llegar a ese nivel. */
    public long total(int level) {
        long steps = level - 1;
        return steps * first + more * steps * (steps - 1) / 2;
    }

    /** De 0 a 5, según las tandas que lleva de eso. */
    public int rank(int cooked) {
        return (int) mastery.stream().filter(n -> cooked >= n).count();
    }

    /** Las tandas que pide el rango siguiente, o 0 si ya los tiene todos. */
    public int next(int cooked) {
        return mastery.stream().filter(n -> cooked < n).findFirst().orElse(0);
    }

    /**
     * Lo que gana con una tanda.
     *
     * @param steps recetas distintas que lleva detrás, con la suya
     * @param bonus lo que la multiplica
     */
    public long gain(Chef chef, String id, boolean edible, int steps, double bonus) {
        double full = edible ? dish + 2.0 * step * steps : prep + step * steps;
        long same = chef.recent.stream().skip(Math.max(0, chef.recent.size() - last)).filter(id::equals).count();
        double fresh = 1 - (1 - floor) * Math.min(1, same / (last * REPEATED));
        return Math.max(1, Math.round(full * fresh * bonus));
    }
}
