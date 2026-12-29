package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Las marcas de un recolector o de un extremo de tubería: solo eso, o todo menos eso. Con la tarjeta avanzada son 27 y cada
 * una puede pasar por alto parte del ítem y llevar una cantidad. Lo que no se ve sin la tarjeta no cuenta, pero no se borra.
 */
public final class Filter {
    private static final String MARKS = "filter";
    private static final String MODE = "filter_mode";
    private static final String EXCEPT = "except";
    /** Las del filtro que traen puesto. */
    public static final int BASIC = 9;
    /** Con la tarjeta. */
    public static final int ADVANCED = 27;
    /** Lo más que puede pedir una marca: un cofre doble lleno. */
    public static final int MAX_AMOUNT = 54 * 64;

    /** Lo que una marca puede pasar por alto. */
    public enum Part {
        NAME, ENCHANTMENTS, WEAR;

        private char letter() { return Character.toLowerCase(name().charAt(0)); }
    }

    /**
     * Una marca: {@code sample}, y con la tarjeta {@code ;letras;cantidad}.
     *
     * @param amount cuánto dejar en el cofre o a cuánto llegar; 0 = sin cantidad
     */
    public record Mark(String sample, Set<Part> ignored, int amount) {
        private static Mark read(String raw) {
            String[] p = raw.split(";", -1);
            Set<Part> ignored = EnumSet.noneOf(Part.class);
            if (p.length > 1) for (Part x : Part.values()) if (p[1].indexOf(x.letter()) >= 0) ignored.add(x);
            int amount = 0;
            try {
                if (p.length > 2) amount = Math.clamp(Integer.parseInt(p[2]), 0, MAX_AMOUNT);
            } catch (NumberFormatException e) { // tocado a mano: sin cantidad
            }
            return new Mark(p[0], ignored, amount);
        }

        private String write() {
            if (ignored.isEmpty() && amount == 0) return sample;
            StringBuilder s = new StringBuilder(sample).append(';');
            ignored.forEach(x -> s.append(x.letter()));
            return s.append(';').append(amount).toString();
        }
    }

    private Filter() {}

    /** Las marcas y su modo como se guardan, para saber si cambiaron; null si no hay ninguna. */
    public static String raw(DeviceView d) {
        String marks = d.data(MARKS);
        return marks == null ? null : marks + '\n' + d.data(MODE);
    }

    /** Las marcas enteras; null = hueco. */
    public static List<Mark> marks(DeviceView d, int size) {
        List<Mark> out = new ArrayList<>();
        for (String raw : Samples.read(d, MARKS, size)) out.add(raw == null ? null : Mark.read(raw));
        return out;
    }

    /** Marca un ítem o, con {@code item} vacío, borra la marca. Falso, sin cambiar nada, si ya no caben más datos. */
    public static boolean mark(DeviceView d, int i, ItemStack item, RecipeItems items, Stacks stacks) {
        return set(d, i, stacks.empty(item) ? null : new Mark(Samples.of(item, items, stacks), Set.of(), 0));
    }

    /** Que esa marca mire o no esa parte del ítem. */
    public static void toggle(DeviceView d, int i, Part part) {
        Mark m = marks(d, ADVANCED).get(i);
        if (m == null) return;
        Set<Part> ignored = m.ignored().isEmpty() ? EnumSet.noneOf(Part.class) : EnumSet.copyOf(m.ignored());
        if (!ignored.remove(part)) ignored.add(part);
        set(d, i, new Mark(m.sample(), ignored, m.amount()));
    }

    /** La cantidad de esa marca, de 0 a {@link #MAX_AMOUNT}. */
    public static void amount(DeviceView d, int i, int amount) {
        Mark m = marks(d, ADVANCED).get(i);
        if (m != null) set(d, i, new Mark(m.sample(), m.ignored(), Math.clamp(amount, 0, MAX_AMOUNT)));
    }

    private static boolean set(DeviceView d, int i, Mark m) {
        List<String> all = Samples.read(d, MARKS, ADVANCED);
        all.set(i, m == null ? null : m.write());
        int end = all.size();
        while (end > 0 && all.get(end - 1) == null) end--;
        return Samples.write(d, MARKS, all.subList(0, end));
    }

    /** Si lo marcado es lo que deja, y no lo único que coge. */
    public static boolean except(DeviceView d) {
        return EXCEPT.equals(d.data(MODE));
    }

    public static void toggle(DeviceView d) {
        d.data(MODE, except(d) ? null : EXCEPT);
    }

    /** Qué pasa con las marcas de serie, leído una vez para toda una pasada; sin marcas, todo. */
    public static Predicate<ItemStack> of(DeviceView d, int size, RecipeItems items, Stacks stacks) {
        return rules(d, size, false, items, stacks)::passes;
    }

    /** Las marcas, leídas una vez para toda una pasada. Con {@code advanced}, también lo que pasan por alto y su cantidad. */
    public static Rules rules(DeviceView d, int size, boolean advanced, RecipeItems items, Stacks stacks) {
        List<Rule> rules = marks(d, size).stream().filter(Objects::nonNull)
                .map(m -> new Rule(advanced ? m : new Mark(m.sample(), Set.of(), 0), items, stacks)).toList();
        return new Rules(rules, except(d), items);
    }

    /** Una marca lista para comparar. */
    public static final class Rule {
        private final Mark mark;
        private final RecipeItems items;
        private final Stacks stacks;
        /** El ítem marcado sin lo que pasa por alto; null si no pasa nada por alto. */
        private final ItemStack bare;

        private Rule(Mark mark, RecipeItems items, Stacks stacks) {
            this.mark = mark;
            this.items = items;
            this.stacks = stacks;
            this.bare = mark.ignored().isEmpty() ? null : stacks.without(Samples.icon(mark.sample(), items, stacks), mark.ignored());
        }

        public int amount() { return mark.amount(); }

        /** Si ese ítem es de esta marca. */
        public boolean matches(ItemStack s) { return matches(s, items.keyOf(s)); }

        private boolean matches(ItemStack s, String key) {
            if (Samples.matches(mark.sample(), s, key, stacks)) return true;
            return bare != null && !stacks.empty(bare) && s.getType() == bare.getType()
                    && stacks.similar(stacks.without(s, mark.ignored()), bare);
        }
    }

    /** @param except si lo marcado es lo que no pasa */
    public record Rules(Collection<Rule> rules, boolean except, RecipeItems items) {
        /** La marca de ese ítem, o null. */
        public Rule of(ItemStack s) {
            if (rules.isEmpty()) return null;
            String key = items.keyOf(s);
            for (Rule r : rules) if (r.matches(s, key)) return r;
            return null;
        }

        /** Una marca con cantidad pone un tope, y pasa en los dos modos. */
        public boolean passes(ItemStack s) { return passes(of(s)); }

        public boolean passes(Rule r) {
            return r == null ? except || rules.isEmpty() : !except || r.amount() > 0;
        }
    }
}
