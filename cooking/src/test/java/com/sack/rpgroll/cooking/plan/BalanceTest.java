package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Las cuentas de todo lo que se come, con el contenido del jar. Deja la tabla en build/balance.csv. */
class BalanceTest {

    private static final ContentRegistry CONTENT = Bundled.get();
    private static final Effort EFFORT = new Effort(CONTENT);

    private record Row(CookItem item, Recipe recipe, int hunger, double raw, int steps, double ticks) {
    }

    private static List<Row> rows() {
        return CONTENT.recipes().stream().filter(r -> CONTENT.item(r.output()).filter(i -> i.kind().edible()).isPresent()).map(r -> {
            CookItem item = CONTENT.item(r.output()).orElseThrow();
            int portions = Math.max(1, item.portions());
            return new Row(item, r, EFFORT.hunger(item.ref()), EFFORT.raw(item.ref()) / portions, EFFORT.steps(item.ref()), ticks(item.ref()) / portions);
        }).sorted(Comparator.comparing((Row r) -> r.item().kind()).thenComparing(Row::raw)).toList();
    }

    /** Ticks de estación por unidad, desde cero. */
    private static double ticks(ItemRef ref) {
        Recipe r = CookPlan.maker(CONTENT, ref).orElse(null);
        if (r == null || !r.output().equals(ref)) {
            return 0;
        }
        double sum = r.ticks();
        for (Part p : r.parts()) {
            sum += p.amount() * ticks(p.options().getFirst());
        }
        return sum / r.amount();
    }

    /** Lo que quitaría de hambre lo crudo de una ración pasado por un horno de Minecraft, sin este plugin. */
    private static double vanilla(ItemRef ref) {
        Recipe r = CookPlan.maker(CONTENT, ref).orElse(null);
        if (r == null || !r.output().equals(ref)) {
            return VANILLA.getOrDefault(ref.toString(), 0.0);
        }
        return r.parts().stream().mapToDouble(p -> p.amount() * vanilla(p.options().getFirst())).sum() / r.amount();
    }

    private static final Map<String, Double> VANILLA = Map.ofEntries(Map.entry("minecraft:beef", 8.0), Map.entry("minecraft:porkchop", 8.0),
            Map.entry("minecraft:mutton", 6.0), Map.entry("minecraft:chicken", 6.0), Map.entry("minecraft:rabbit", 5.0), Map.entry("minecraft:cod", 5.0),
            Map.entry("minecraft:salmon", 6.0), Map.entry("minecraft:potato", 5.0), Map.entry("minecraft:wheat", 5 / 3.0), Map.entry("minecraft:apple", 4.0),
            Map.entry("minecraft:carrot", 3.0), Map.entry("minecraft:beetroot", 1.0), Map.entry("minecraft:melon_slice", 2.0),
            Map.entry("minecraft:sweet_berries", 2.0), Map.entry("minecraft:glow_berries", 2.0), Map.entry("minecraft:honey_bottle", 6.0),
            Map.entry("minecraft:golden_carrot", 6.0), Map.entry("minecraft:pumpkin", 2.0));

    /** Cocinar nunca rinde menos que echar lo mismo a un horno y comérselo. Una bebida no se toma por el hambre. */
    @Test
    void aDishFeedsMoreThanItsIngredientsWould() {
        assertEquals(List.of(), rows().stream().filter(r -> r.item().kind() != ItemKind.DRINK && r.hunger() < 14
                && r.hunger() < Math.ceil(vanilla(r.item().ref()) / Math.max(1, r.item().portions()))).map(r -> r.item().id()).toList());
    }

    /** Lo que se abre más tarde no es peor en todo que otra cosa con el mismo efecto que ya se sabía hacer. */
    @Test
    void whatIsLearnedIsWorthIt() {
        List<Row> rows = rows();
        assertEquals(List.of(), rows.stream().filter(r -> r.recipe().unlock() != null).filter(r -> rows.stream().anyMatch(o -> o.recipe().unlock() == null
                && o.item().kind() == r.item().kind() && o.item().effect().equals(r.item().effect()) && o.hunger() > r.hunger() && o.raw() < r.raw()
                && o.steps() < r.steps() && o.ticks() < r.ticks())).map(r -> r.item().id()).toList());
    }

    @Test
    void table() throws IOException {
        StringBuilder out = new StringBuilder("tipo;id;estación;hambre;crudos;pasos;segundos;efecto;vanilla\n");
        rows().forEach(r -> out.append(String.format(Locale.ROOT, "%s;%s;%s;%d;%.1f;%d;%.0f;%s;%s%n", r.item().kind(), r.item().id(), r.recipe().station(),
                r.hunger(), r.raw(), r.steps(), r.ticks() / 20, r.item().effect(), Math.round(10 * vanilla(r.item().ref()) / Math.max(1, r.item().portions())) / 10.0)));
        Files.writeString(Path.of("build/balance.csv"), out);
    }
}
