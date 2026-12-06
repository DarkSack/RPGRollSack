package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.recipe.TableCrafter.Result;
import com.sack.rpgroll.utilities.recipe.TableCrafter.Stop;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Los ítems de Utilities son «PAPER#id»; una batería lleva además su número, como su reserva propia. */
class TableCrafterTest {
    private final FakeStacks stacks = new FakeStacks();
    private int batteries;
    private final RecipeItems items = new RecipeItems(this::create, this::utilId, s -> utilId(s).isPresent(),
            m -> stacks.of(m.name(), 1), stacks);

    private Optional<ItemStack> create(String id) {
        if (id.equals("unknown")) return Optional.empty();
        return Optional.of(stacks.of("PAPER#" + id + (id.equals("battery_portable") ? "#" + ++batteries : ""), 1));
    }

    private Optional<String> utilId(ItemStack s) {
        String k = stacks.kind(s);
        return k.startsWith("PAPER#") ? Optional.of(k.substring("PAPER#".length())) : Optional.empty();
    }

    private static UtilRecipe recipe(long energy, Part output, Part... inputs) {
        return new UtilRecipe("test", TableType.id(2), 2, 0, List.of(inputs), output, energy);
    }

    /** {@code size} casillas llenas de tierra, para cambiar las que hagan falta. */
    private ItemStack[] full(int size) {
        ItemStack[] out = new ItemStack[size];
        for (int i = 0; i < size; i++) out[i] = stacks.of("DIRT", 64);
        return out;
    }

    private List<String> dump(ItemStack[] contents) {
        return Arrays.stream(contents).map(s -> stacks.empty(s) ? "-" : stacks.kind(s) + " x" + s.getAmount()).toList();
    }

    /** Simula y comprueba lo que vale siempre: {@code storage} intacto y ninguna pila compartida con el resultado. */
    private Result run(ItemStack[] storage, UtilRecipe r, int max, long stored) {
        ItemStack[] refs = storage.clone();
        List<String> before = dump(storage);
        Result result = TableCrafter.simulate(storage, r, max, stored, items, stacks);
        assertEquals(before, dump(storage));
        assertEquals(storage.length, result.after().length);
        for (int i = 0; i < refs.length; i++) {
            assertSame(refs[i], storage[i]);
            if (refs[i] == null) continue;
            verify(refs[i], never()).setAmount(anyInt());
            for (ItemStack a : result.after()) assertNotSame(refs[i], a);
        }
        if (result.crafts() == 0) {
            assertEquals(before, dump(result.after()));
            assertEquals(stored, result.energyLeft());
        }
        return result;
    }

    private static void assertResult(int crafts, Stop stop, long energyLeft, Result r) {
        assertEquals(List.of(crafts, stop, energyLeft), List.of(r.crafts(), r.stop(), r.energyLeft()));
    }

    @Test void takesExactlyTheIngredients() {
        ItemStack[] storage = {stacks.of("IRON_INGOT", 3), null, stacks.of("PAPER#gear", 5),
                stacks.of("IRON_INGOT#renamed", 9), stacks.of("IRON_INGOT", 2), stacks.of("DIRT", 7), stacks.air()};
        UtilRecipe r = recipe(0, new Part("wire", 3), new Part("IRON_INGOT", 4), new Part("gear", 2));
        Result result = run(storage, r, 1, 0);
        assertResult(1, Stop.NONE, 0, result);
        assertEquals(List.of("PAPER#wire x3", "-", "PAPER#gear x3", "IRON_INGOT#renamed x9", "IRON_INGOT x1",
                "DIRT x7", "-"), dump(result.after()));
    }

    @Test void outputsJoinSimilarStacksBeforeUsingHoles() {
        ItemStack[] storage = {null, stacks.of("PAPER#wire#renamed", 1), stacks.of("PAPER#wire", 62),
                stacks.of("IRON_INGOT", 2)};
        Result result = run(storage, recipe(0, new Part("wire", 3), new Part("IRON_INGOT", 1)), 1, 0);
        assertEquals(List.of("PAPER#wire x1", "PAPER#wire#renamed x1", "PAPER#wire x64", "IRON_INGOT x1"),
                dump(result.after()));
    }

    @Test void anEmptyStackIsAHoleToo() {
        ItemStack[] storage = {stacks.of("IRON_INGOT", 5), stacks.air()};
        Result result = run(storage, recipe(0, new Part("wire", 3), new Part("IRON_INGOT", 2)), 1, 0);
        assertResult(1, Stop.NONE, 0, result);
        assertEquals(List.of("IRON_INGOT x3", "PAPER#wire x3"), dump(result.after()));
    }

    @Test void usesSpaceFreedByIngredients() {
        ItemStack[] storage = full(36);
        storage[10] = stacks.of("IRON_INGOT", 2);
        List<String> expected = new ArrayList<>(dump(storage));
        expected.set(10, "PAPER#wire x3");
        Result result = run(storage, recipe(1000, new Part("wire", 3), new Part("IRON_INGOT", 2)), 64, 5000);
        assertResult(1, Stop.INGREDIENTS, 4000, result);
        assertEquals(expected, dump(result.after()));
    }

    @Test void noSpaceTakesNothing() {
        ItemStack[] storage = full(36);
        storage[10] = stacks.of("IRON_INGOT", 5);
        UtilRecipe r = recipe(1000, new Part("wire", 3), new Part("IRON_INGOT", 2));
        assertResult(0, Stop.SPACE, 5000, run(storage, r, 64, 5000));

        storage[20] = stacks.of("PAPER#wire", 62); // caben 2 de los 3: tampoco
        assertResult(0, Stop.SPACE, 5000, run(storage, r, 64, 5000));

        stacks.max = k -> k.contains("battery_portable") ? 1 : 64;
        storage[20] = null; // cabe una batería de las dos
        assertResult(0, Stop.SPACE, 5000,
                run(storage, recipe(1000, new Part("battery_portable", 2), new Part("IRON_INGOT", 2)), 64, 5000));
    }

    @Test void bulkStopsAtWhatIsAffordable() {
        UtilRecipe r = recipe(1000, new Part("wire", 1), new Part("IRON_INGOT", 2));
        ItemStack[] ten = new ItemStack[36];
        ten[0] = stacks.of("IRON_INGOT", 15);
        ten[7] = stacks.of("IRON_INGOT", 6); // 21: para 10 y sobra 1

        Result energy = run(ten, r, 64, 3999);
        assertResult(3, Stop.ENERGY, 999, energy);
        assertEquals(15, have(energy.after(), "IRON_INGOT"));
        assertEquals(3, have(energy.after(), "wire"));

        Result ingredients = run(ten, r, 64, 1_000_000);
        assertResult(10, Stop.INGREDIENTS, 990_000, ingredients);
        assertEquals(1, have(ingredients.after(), "IRON_INGOT"));
        assertEquals(10, have(ingredients.after(), "wire"));

        ItemStack[] hundred = new ItemStack[36];
        for (int i = 0; i < 4; i++) hundred[i] = stacks.of("IRON_INGOT", 50);
        Result all = run(hundred, r, 64, 100_000);
        assertResult(64, Stop.NONE, 36_000, all);
        assertEquals(200 - 128, have(all.after(), "IRON_INGOT"));
        assertEquals(64, have(all.after(), "wire"));
    }

    @Test void bulkStopsWhenFull() {
        ItemStack[] storage = full(36);
        storage[0] = stacks.of("IRON_INGOT", 64);
        storage[5] = stacks.of("PAPER#wire", 57); // caben 2 vueltas de 3 y sobra 1
        List<String> expected = new ArrayList<>(dump(storage));
        expected.set(0, "IRON_INGOT x60");
        expected.set(5, "PAPER#wire x63");
        Result result = run(storage, recipe(1000, new Part("wire", 3), new Part("IRON_INGOT", 2)), 64, 100_000);
        assertResult(2, Stop.SPACE, 98_000, result);
        assertEquals(expected, dump(result.after()));
    }

    @Test void tierOneCostsNothingAtAnyTable() throws Exception {
        RecipeRegistry registry = new RecipeRegistry(RecipesConfigTest.bundledWithDevices().recipes());
        for (int table = 1; table <= 3; table++) {
            List<UtilRecipe> tierOne = registry.forTable(table).stream().filter(r -> r.tier() == 1).toList();
            assertEquals(22, tierOne.size());
            for (UtilRecipe r : tierOne) {
                ItemStack[] storage = new ItemStack[36];
                for (int i = 0; i < r.inputs().size(); i++) {
                    Part p = r.inputs().get(i);
                    storage[i] = stacks.of(Character.isLowerCase(p.key().charAt(0)) ? "PAPER#" + p.key() : p.key(),
                            p.amount());
                }
                Result result = run(storage, r, 1, 0);
                assertResult(1, Stop.NONE, 0, result);
                assertEquals(r.output().amount(), Arrays.stream(result.after()).filter(s -> !stacks.empty(s))
                        .mapToInt(ItemStack::getAmount).sum(), r.id());
            }
        }
    }

    @Test void checksIngredientsThenEnergyThenSpace() {
        UtilRecipe r = recipe(1000, new Part("wire", 3), new Part("IRON_INGOT", 2));
        ItemStack[] storage = full(2);
        assertResult(0, Stop.INGREDIENTS, 0, run(storage, r, 1, 0));
        storage[0] = stacks.of("IRON_INGOT", 3);
        assertResult(0, Stop.ENERGY, 999, run(storage, r, 1, 999));
        assertResult(0, Stop.SPACE, 1000, run(storage, r, 1, 1000));
        assertResult(0, Stop.NONE, 1000, run(storage, r, 0, 1000));
    }

    @Test void ingredientsLeaveBeforeTheOutputArrives() {
        ItemStack[] storage = {stacks.of("PAPER#wire", 64)};
        Result same = run(storage, recipe(0, new Part("wire", 2), new Part("wire", 2)), 1, 0);
        assertResult(1, Stop.NONE, 0, same);
        assertEquals(List.of("PAPER#wire x64"), dump(same.after()));
        assertResult(0, Stop.SPACE, 0, run(storage, recipe(0, new Part("wire", 3), new Part("wire", 2)), 1, 0));

        // Lo fabricado en una vuelta vale en la siguiente, y nada más: 5 -> 3 -> 1
        Result down = run(new ItemStack[]{stacks.of("PAPER#wire", 5)},
                recipe(0, new Part("wire", 1), new Part("wire", 3)), 64, 0);
        assertResult(2, Stop.INGREDIENTS, 0, down);
        assertEquals(List.of("PAPER#wire x1"), dump(down.after()));
    }

    /** Una receta con rejilla repite la clave en varias casillas y lleva huecos. */
    @Test void repeatedKeysAreAddedUp() {
        UtilRecipe r = recipe(0, new Part("wire", 1), new Part("IRON_INGOT", 2), Part.EMPTY, new Part("IRON_INGOT", 2));
        assertResult(0, Stop.INGREDIENTS, 0, run(new ItemStack[]{stacks.of("IRON_INGOT", 3), null}, r, 1, 0));
        Result result = run(new ItemStack[]{stacks.of("IRON_INGOT", 3), stacks.of("IRON_INGOT", 2), null}, r, 1, 0);
        assertResult(1, Stop.NONE, 0, result);
        assertEquals(List.of("PAPER#wire x1", "IRON_INGOT x1", "-"), dump(result.after()));
    }

    @Test void anOutputThatCannotBeCreatedCraftsNothing() {
        ItemStack[] storage = {stacks.of("IRON_INGOT", 2), null};
        assertResult(0, Stop.SPACE, 5000,
                run(storage, recipe(1000, new Part("unknown", 1), new Part("IRON_INGOT", 2)), 64, 5000));
    }

    @Test void everyBatteryIsItsOwn() {
        stacks.max = k -> k.contains("battery_portable") ? 1 : 64;
        ItemStack[] storage = new ItemStack[6];
        storage[0] = stacks.of("IRON_INGOT", 10);
        Result result = run(storage, recipe(0, new Part("battery_portable", 2), new Part("IRON_INGOT", 1)), 64, 0);
        assertResult(2, Stop.SPACE, 0, result); // 5 huecos: la tercera vuelta solo tiene uno
        Set<String> kinds = new HashSet<>();
        for (int i = 1; i <= 4; i++) {
            assertEquals(1, result.after()[i].getAmount());
            assertTrue(kinds.add(stacks.kind(result.after()[i])), "reserva repetida");
        }
        assertTrue(stacks.empty(result.after()[5]));
        assertEquals(8, have(result.after(), "IRON_INGOT"));
    }

    @Test void countAddsUpOnlyValidStacks() {
        ItemStack[] storage = {stacks.of("IRON_INGOT", 64), null, stacks.of("IRON_INGOT#renamed", 10),
                stacks.of("PAPER#gear", 4), stacks.air(), stacks.of("IRON_INGOT", 6)};
        assertEquals(Map.of("IRON_INGOT", 70, "gear", 4), TableCrafter.count(storage, items));
    }

    /** Como {@link #items}, pero apunta cada pila cuya clave se lee. */
    private RecipeItems counting(List<ItemStack> read) {
        return new RecipeItems(this::create, s -> {
            read.add(s);
            return utilId(s);
        }, s -> utilId(s).isPresent(), m -> stacks.of(m.name(), 1), stacks);
    }

    @Test void countReadsEachSlotOnce() {
        List<ItemStack> read = new ArrayList<>();
        ItemStack[] storage = {stacks.of("IRON_INGOT", 1), null, stacks.of("PAPER#gear", 2), stacks.of("IRON_INGOT", 3)};
        TableCrafter.count(storage, counting(read));
        assertEquals(List.of(storage[0], storage[2], storage[3]), read);
    }

    @Test void bulkReadsEachStackOnce() {
        ItemStack[] storage = full(36);
        storage[0] = stacks.of("IRON_INGOT", 64);
        storage[1] = null;
        for (int i = 2; i < 20; i++) storage[i] = stacks.of("DIRT#renamed", 64); // sin clave: tampoco se releen
        List<ItemStack> read = new ArrayList<>();
        Result result = TableCrafter.simulate(storage, recipe(1000, new Part("wire", 1), new Part("IRON_INGOT", 1)),
                64, 100_000, counting(read), stacks);

        // Las 35 del principio y, en cada una de las otras 63 vueltas, las 2 que cambió la anterior
        assertEquals(35 + 63 * 2, read.size());
        assertEquals(read.size(), new HashSet<>(read).size(), "una pila se leyó más de una vez");
        assertResult(64, Stop.NONE, 36_000, result);
        List<String> expected = new ArrayList<>(dump(storage));
        expected.set(0, "-");
        expected.set(1, "PAPER#wire x64");
        assertEquals(expected, dump(result.after()));
    }

    private int have(ItemStack[] storage, String key) {
        return TableCrafter.count(storage, items).getOrDefault(key, 0);
    }
}
