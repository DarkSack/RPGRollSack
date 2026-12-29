package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationLogicTest {

    private static final UUID SOMEONE = new UUID(0, 1);

    /** Un montón de algo; en un utensilio, {@code n} es siempre 1 y los usos van en {@code uses}. */
    private record Thing(String id, int n, int uses) {
        Thing(String id, int n) {
            this(id, n, 0);
        }

        @Override
        public String toString() {
            return n + " " + id;
        }
    }

    /** Lo de fuera de la estación, sin servidor. */
    private static final class Kitchen implements StationLogic.Env<Thing> {
        private Heat heat = Heat.LOW;
        private boolean sun;
        private final Map<String, Recipe> recipes = new HashMap<>();
        private final Set<String> changed = new HashSet<>();
        private final Map<String, String> vessels = new HashMap<>();
        private final List<String> finished = new ArrayList<>();

        private Recipe add(Recipe r) {
            recipes.put(r.id(), r);
            return r;
        }

        @Override
        public Heat heat() {
            return heat;
        }

        @Override
        public boolean sun() {
            return sun;
        }

        @Override
        public Optional<Recipe> recipe(String id) {
            return Optional.ofNullable(recipes.get(id));
        }

        @Override
        public boolean pays(Recipe recipe, List<Thing> batch) {
            return !changed.contains(recipe.id());
        }

        @Override
        public List<Thing> outputsOf(Recipe r, List<Thing> batch, Thing utensil, Hand hand) {
            return List.of(new Thing(r.output().id(), r.amount()));
        }

        @Override
        public Thing vesselOf(Thing item) {
            String vessel = vessels.get(item.id());
            return vessel == null ? null : new Thing(vessel, item.n());
        }

        @Override
        public boolean isUtensil(Thing item, String utensil) {
            return item.id().startsWith(utensil);
        }

        @Override
        public double speed(Thing utensil) {
            return utensil.id().endsWith("fast") ? 2 : 1;
        }

        @Override
        public Thing wear(Thing utensil) {
            return utensil.uses() <= 1 ? null : new Thing(utensil.id(), 1, utensil.uses() - 1);
        }

        @Override
        public int amount(Thing item) {
            return item.n();
        }

        @Override
        public Thing withAmount(Thing item, int amount) {
            return new Thing(item.id(), amount, item.uses());
        }

        @Override
        public int maxStack(Thing item) {
            return 64;
        }

        @Override
        public boolean similar(Thing a, Thing b) {
            return a.id().equals(b.id());
        }

        @Override
        public void finished(Running<Thing> running) {
            finished.add(running.recipe() + " " + running.by().getLeastSignificantBits());
        }
    }

    private final Kitchen kitchen = new Kitchen();
    private final Recipe soup = kitchen.add(recipe("soup", StationKind.POT, 100, 2, 0, Heat.LOW, null));
    private final Recipe loaf = kitchen.add(recipe("loaf", StationKind.OVEN, 800, 0, 0, Heat.NONE, null));
    private final Recipe slices = kitchen.add(recipe("slices", StationKind.BOARD, 40, 0, 0, Heat.NONE, "knife"));
    private final Recipe salt = kitchen.add(recipe("salt", StationKind.EVAPORATOR, 101, 3, 0, Heat.NONE, null));

    private static Recipe recipe(String id, StationKind kind, int ticks, int water, int milk, Heat heat, String utensil) {
        return new Recipe(id, kind, List.of(new Part(List.of(ItemRef.own("stuff")), 1)), water, milk, ItemRef.own(id),
                1, ticks, heat, utensil, null, null, 0, null, null);
    }

    private static StationState<Thing> station(StationKind kind) {
        StationState<Thing> state = new StationState<>(kind, SOMEONE);
        state.water(Recipe.TANK);
        return state;
    }

    private StationLogic.Result queue(StationState<Thing> state, Recipe r, int batches) {
        return StationLogic.enqueue(state, r, SOMEONE, Hand.NONE,
                IntStream.range(0, batches).mapToObj(i -> List.of(new Thing("stuff", 1))).toList(), kitchen);
    }

    private static List<String> outputs(StationState<Thing> state) {
        return state.outputs().stream().filter(Objects::nonNull).map(Thing::toString).toList();
    }

    private static int pending(StationState<Thing> state) {
        return state.queue().stream().mapToInt(o -> o.batches().size()).sum();
    }

    private static void fill(StationState<Thing> state) {
        for (int i = 0; i < StationState.OUTPUTS; i++) {
            state.output(i, new Thing("junk" + i, 64));
        }
    }

    @Test
    void tellsOncePerBatchAndOnlyWhenItsResultIsOut() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 2);
        StationLogic.advance(state, 99, kitchen);
        assertEquals(List.of(), kitchen.finished);
        fill(state);
        StationLogic.advance(state, 1, kitchen);
        assertEquals(List.of(), kitchen.finished);
        state.output(0, null);
        StationLogic.advance(state, 1, kitchen);
        assertEquals(List.of("soup 1"), kitchen.finished);
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(List.of("soup 1", "soup 1"), kitchen.finished);
    }

    @Test
    void aFastCookTakesLess() {
        StationState<Thing> state = station(StationKind.BOARD);
        state.utensil(new Thing("knife fast", 1, 9));
        StationLogic.enqueue(state, slices, SOMEONE, new Hand(0, 1.25, 1), List.of(List.of(new Thing("stuff", 1))), kitchen);
        StationLogic.advance(state, 0, kitchen);
        assertEquals(16, state.running().total());
    }

    @Test
    void spendsAtStart() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 2);
        assertEquals(12, state.water());

        assertTrue(StationLogic.advance(state, 1, kitchen));

        assertEquals(10, state.water());
        assertEquals(1, pending(state));
        assertEquals(1, state.running().done());
        assertTrue(outputs(state).isEmpty());

        StationLogic.advance(state, 99, kitchen);
        assertEquals(List.of("1 soup"), outputs(state));
        assertEquals(8, state.water(), "la segunda empieza en cuanto acaba la primera");

        StationLogic.advance(state, 500, kitchen);
        assertEquals(List.of("2 soup"), outputs(state));
        assertNull(state.running());
        assertTrue(state.queue().isEmpty());
        assertFalse(StationLogic.advance(state, 500, kitchen), "sin nada que hacer no cambia");
    }

    @Test
    void waitsForWaterAndMilk() {
        StationState<Thing> state = station(StationKind.POT);
        state.water(1);
        queue(state, soup, 1);
        StationLogic.advance(state, 500, kitchen);
        assertNull(state.running());
        assertEquals(1, state.water());

        Recipe cream = kitchen.add(recipe("cream", StationKind.POT, 10, 0, 3, Heat.LOW, null));
        StationState<Thing> dairy = station(StationKind.POT);
        queue(dairy, cream, 2);
        dairy.milk(5);
        StationLogic.advance(dairy, 500, kitchen);
        assertEquals(List.of("1 cream"), outputs(dairy));
        assertEquals(2, dairy.milk());
    }

    @Test
    void waitsForRoom() {
        StationState<Thing> state = station(StationKind.POT);
        fill(state);
        queue(state, soup, 1);
        StationLogic.advance(state, 500, kitchen);
        assertNull(state.running());
        assertEquals(12, state.water());

        assertNotNull(StationLogic.take(state, 0, state.revision()));
        StationLogic.advance(state, 100, kitchen);
        assertTrue(outputs(state).contains("1 soup"));
    }

    @Test
    void pausesWithoutHeat() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 1);
        StationLogic.advance(state, 60, kitchen);
        kitchen.heat = Heat.NONE;
        assertFalse(StationLogic.advance(state, 1000, kitchen));
        assertEquals(60, state.running().done());

        kitchen.heat = Heat.HIGH;
        StationLogic.advance(state, 40, kitchen);
        assertEquals(List.of("1 soup"), outputs(state));
    }

    /** Un carbón, 1600 ticks: dos hornadas, y la tercera no llega a gastar sus ingredientes. */
    @Test
    void burnsFuel() {
        StationState<Thing> state = station(StationKind.OVEN);
        state.fuel(1600);
        queue(state, loaf, 3);
        StationLogic.advance(state, 5000, kitchen);
        assertEquals(List.of("2 loaf"), outputs(state));
        assertEquals(0, state.fuel());
        assertNull(state.running());
        assertEquals(1, pending(state));
    }

    @Test
    void idleOvenKeepsItsFuel() {
        StationState<Thing> state = station(StationKind.OVEN);
        state.fuel(1000);
        queue(state, loaf, 1);
        StationLogic.advance(state, 5000, kitchen);
        assertEquals(200, state.fuel());
    }

    /** La salsa que va en la sopa devuelve su tarro. */
    @Test
    void returnsVessels() {
        kitchen.vessels.put("salsa", "jar");
        StationState<Thing> state = station(StationKind.POT);
        StationLogic.enqueue(state, soup, SOMEONE, Hand.NONE, List.of(List.of(new Thing("salsa", 2), new Thing("stuff", 1))), kitchen);
        StationLogic.advance(state, 100, kitchen);
        assertEquals(List.of("1 soup", "2 jar"), outputs(state));
    }

    @Test
    void sunDoubles() {
        StationState<Thing> state = station(StationKind.EVAPORATOR);
        kitchen.heat = Heat.NONE;
        queue(state, salt, 1);
        StationLogic.advance(state, 50, kitchen);
        assertEquals(50, state.running().done());
        kitchen.sun = true;
        StationLogic.advance(state, 25, kitchen);
        assertEquals(100, state.running().done());
        StationLogic.advance(state, 1, kitchen);
        assertEquals(List.of("1 salt"), outputs(state));

        kitchen.sun = false;
        kitchen.heat = Heat.LOW;
        queue(state, salt, 1);
        StationLogic.advance(state, 51, kitchen);
        assertEquals(List.of("2 salt"), outputs(state), "con calor debajo también");
    }

    @Test
    void utensilIsNeededSpeedsUpAndBreaks() {
        StationState<Thing> state = station(StationKind.BOARD);
        assertEquals(StationLogic.Result.NO_UTENSIL, queue(state, slices, 1));
        state.utensil(new Thing("spoon", 1, 9));
        assertEquals(StationLogic.Result.NO_UTENSIL, queue(state, slices, 1));

        state.utensil(new Thing("knife_fast", 1, 2));
        assertEquals(StationLogic.Result.OK, queue(state, slices, 3));
        StationLogic.advance(state, 20, kitchen);
        assertEquals(List.of("1 slices"), outputs(state));
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(List.of("2 slices"), outputs(state));
        assertNull(state.utensil(), "se rompió al segundo uso");
        assertEquals(1, pending(state));
    }

    @Test
    void queueHasALimit() {
        StationState<Thing> state = station(StationKind.POT);
        for (int i = 0; i < StationState.QUEUE; i++) {
            assertEquals(StationLogic.Result.OK, queue(state, soup, 1));
        }
        assertEquals(StationLogic.Result.QUEUE_FULL, queue(state, soup, 1));
        assertEquals(StationState.QUEUE, state.queue().size());
    }

    /** Un chunk que estuvo descargado se pone al día de golpe, y queda igual que si no lo hubiera estado. */
    @Test
    void advanceIsAdditive() {
        List<String> ends = new ArrayList<>();
        for (int step : new int[]{1000, 10, 7, 1}) {
            StationState<Thing> pot = station(StationKind.POT);
            queue(pot, soup, 4);
            StationState<Thing> oven = station(StationKind.OVEN);
            oven.fuel(900);
            queue(oven, loaf, 2);
            StationState<Thing> pan = station(StationKind.EVAPORATOR);
            queue(pan, salt, 4);
            for (int left = 1000; left > 0; left -= step) {
                for (StationState<Thing> state : List.of(pot, oven, pan)) {
                    StationLogic.advance(state, Math.min(step, left), kitchen);
                }
            }
            StringBuilder end = new StringBuilder();
            for (StationState<Thing> state : List.of(pot, oven, pan)) {
                end.append(outputs(state)).append(state.running()).append(state.queue()).append(state.water())
                        .append(' ').append(state.fuel()).append('\n');
            }
            ends.add(end.toString());
        }
        assertEquals(1, ends.stream().distinct().count(), ends::toString);
    }

    /** Dos jugadores pulsan el mismo resultado: solo se lo lleva uno. */
    @Test
    void takeTwice() {
        StationState<Thing> state = station(StationKind.POT);
        state.output(0, new Thing("soup", 3));
        state.output(1, new Thing("jar", 1));
        long seen = state.revision();
        assertEquals(new Thing("soup", 3), StationLogic.take(state, 0, seen));
        assertNull(StationLogic.take(state, 0, seen));
        assertNull(StationLogic.take(state, 1, seen), "con una vista vieja no se saca nada");
        assertNotNull(StationLogic.take(state, 1, state.revision()));
        assertNull(StationLogic.take(state, 2, state.revision()));
        assertNull(StationLogic.take(state, 99, state.revision()));
    }

    /** El avance no invalida lo que ve el jugador; si no, con la olla en marcha no podría sacar nada. */
    @Test
    void progressKeepsTheRevision() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 1);
        StationLogic.advance(state, 1, kitchen);
        long seen = state.revision();
        StationLogic.advance(state, 50, kitchen);
        assertEquals(seen, state.revision());
        StationLogic.advance(state, 49, kitchen);
        assertTrue(state.revision() > seen);
    }

    @Test
    void cancelReturnsOnlyPending() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 3);
        StationLogic.advance(state, 1, kitchen);
        List<Thing> given = new ArrayList<>();
        assertTrue(StationLogic.cancel(state, 0, item -> {
            given.add(item);
            return null;
        }, kitchen));
        assertEquals(2, given.stream().mapToInt(Thing::n).sum());
        assertTrue(state.queue().isEmpty());
        assertNotNull(state.running());
        assertFalse(StationLogic.cancel(state, 0, item -> null, kitchen), "ya no hay nada que cancelar");
    }

    /** Con el inventario y las salidas llenos, lo cancelado espera en la cola y no se cocina ni se pierde. */
    @Test
    void cancelKeepsWhatDoesNotFit() {
        StationState<Thing> state = station(StationKind.POT);
        fill(state);
        queue(state, soup, 3);
        assertTrue(StationLogic.cancel(state, 0, item -> item, kitchen));
        assertEquals(1, state.queue().size());
        long seen = state.revision();
        assertFalse(StationLogic.advance(state, 1000, kitchen));
        assertNull(state.running());
        assertEquals(seen, state.revision(), "esperar sitio no invalida lo que ve quien viene a vaciarla");

        StationLogic.take(state, 4, state.revision());
        StationLogic.advance(state, 0, kitchen);
        assertTrue(outputs(state).contains("3 stuff"));
        assertTrue(state.queue().isEmpty());
    }

    /** Lo que el jugador solo puede coger en parte se reparte entre él y las salidas. */
    @Test
    void cancelSplitsWhatFits() {
        StationState<Thing> state = station(StationKind.POT);
        StationLogic.enqueue(state, soup, SOMEONE, Hand.NONE, List.of(List.of(new Thing("stuff", 10))), kitchen);
        StationLogic.cancel(state, 0, item -> new Thing("stuff", 7), kitchen);
        assertEquals(List.of("7 stuff"), outputs(state));
    }

    /** Una recarga quita la receta: acaba la que estaba en marcha y lo demás vuelve. */
    @Test
    void recipeGone() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 4);
        StationLogic.advance(state, 1, kitchen);
        kitchen.recipes.clear();
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(List.of("1 soup", "3 stuff"), outputs(state));
        assertTrue(state.queue().isEmpty());
        assertEquals(10, state.water());
    }

    /** Si mientras se cocinaba se llenaron las salidas, el plato espera hecho. */
    @Test
    void finishedDishWaitsForRoom() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 1);
        StationLogic.advance(state, 50, kitchen);
        fill(state);
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(100, state.running().done());
        StationLogic.take(state, 0, state.revision());
        assertTrue(StationLogic.advance(state, 0, kitchen));
        assertTrue(outputs(state).contains("1 soup"));
    }

    @Test
    void bigResultsUseSeveralSlots() {
        Recipe crumbs = kitchen.add(new Recipe("crumbs", StationKind.BOARD, soup.parts(), 0, 0, ItemRef.own("crumbs"), 50, 1,
                Heat.NONE, null, null, null, 0, null, null));
        StationState<Thing> state = station(StationKind.BOARD);
        queue(state, crumbs, 3);
        StationLogic.advance(state, 10, kitchen);
        assertEquals(List.of("64 crumbs", "64 crumbs", "22 crumbs"), outputs(state));
    }

    /** La receta cambió: lo que estaba en marcha termina con lo guardado y lo demás vuelve. */
    @Test
    void recipeChanged() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 4);
        StationLogic.advance(state, 1, kitchen);
        kitchen.changed.add("soup");
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(List.of("1 soup", "3 stuff"), outputs(state));
        assertTrue(state.queue().isEmpty());
    }

    @Test
    void recipeMovedToAnotherStation() {
        StationState<Thing> state = station(StationKind.POT);
        queue(state, soup, 4);
        StationLogic.advance(state, 1, kitchen);
        kitchen.add(recipe("soup", StationKind.PAN, 100, 2, 0, Heat.LOW, null));
        StationLogic.advance(state, 1000, kitchen);
        assertEquals(List.of("1 soup", "3 stuff"), outputs(state));
    }
}
