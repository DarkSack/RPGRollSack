package com.sack.rpgroll.utilities.block;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StockMergeTest {
    private static final String BASE = """
            # Recetas
            energy:
              2: 1000

            recipes:
              # Mesa T1
              rod: {tier: 1, ingredients: {IRON_INGOT: 1}}
              gear: {tier: 1, ingredients: {rod: 2}}
              wire: {tier: 1, ingredients: {COPPER_INGOT: 1}, amount: 2}
            """;
    private static final String ROD = "  rod: {tier: 1, ingredients: {IRON_INGOT: 1}}\n";
    private static final String GEAR = "  gear: {tier: 1, ingredients: {rod: 2}}\n";
    private static final String WIRE = "  wire: {tier: 1, ingredients: {COPPER_INGOT: 1}, amount: 2}\n";
    private static final String NEW_GEAR = "  gear: {tier: 2, ingredients: {rod: 3}}\n";
    private static final String MY_GEAR = "  gear: {tier: 1, ingredients: {DIRT: 1}}\n";

    private static StockMerge.Result merge(String base, String mine, String next) {
        return StockMerge.merge(base, mine, next).orElseThrow();
    }

    /** El mismo archivo con un comentario del dueño al final, para que no cuente como «sin tocar». */
    private static String owned(String text) {
        return text + "# mío\n";
    }

    // ---- la tabla del diseño

    @Test void nothingNewChangesNothing() {
        StockMerge.Result r = merge(BASE, owned(BASE), BASE);
        assertFalse(r.changed());
        assertEquals(owned(BASE), r.text());
    }

    @Test void untouchedEntryIsUpdated() {
        StockMerge.Result r = merge(BASE, owned(BASE), BASE.replace(GEAR, NEW_GEAR));
        assertEquals(owned(BASE.replace(GEAR, NEW_GEAR)), r.text());
        assertEquals(List.of("recipes.gear"), r.updated());
        assertTrue(r.changed());
        assertEquals(Map.of(), r.kept());
    }

    @Test void ownersChangeStays() {
        String mine = BASE.replace(GEAR, MY_GEAR);
        StockMerge.Result r = merge(BASE, mine, BASE.replace(WIRE, WIRE.replace("amount: 2", "amount: 3")));
        assertEquals(mine.replace("amount: 2", "amount: 3"), r.text());
        assertEquals(Map.of(), r.kept());
    }

    @Test void ownersChangeStaysAndIsReported() {
        String mine = BASE.replace(GEAR, MY_GEAR);
        StockMerge.Result r = merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR));
        assertEquals(mine, r.text());
        assertFalse(r.changed());
        assertEquals(Map.of("recipes.gear", NEW_GEAR.strip()), r.kept());
    }

    @Test void deletedStaysDeleted() {
        String mine = BASE.replace(GEAR, "");
        StockMerge.Result same = merge(BASE, mine, BASE), changed = merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR));
        assertEquals(mine, same.text());
        assertEquals(mine, changed.text());
        assertEquals(Map.of(), changed.kept());
    }

    @Test void droppedStockEntryIsRemoved() {
        StockMerge.Result r = merge(BASE, owned(BASE), BASE.replace(GEAR, ""));
        assertEquals(owned(BASE.replace(GEAR, "")), r.text());
        assertEquals(List.of("recipes.gear"), r.removed());
    }

    @Test void droppedStockEntryTheOwnerChangedStays() {
        String mine = BASE.replace(GEAR, MY_GEAR);
        assertEquals(mine, merge(BASE, mine, BASE.replace(GEAR, "")).text());
    }

    @Test void newEntryIsAdded() {
        String next = BASE.replace(GEAR, GEAR + "  coil: {tier: 1, ingredients: {wire: 4}}\n");
        StockMerge.Result r = merge(BASE, owned(BASE), next);
        assertEquals(owned(next), r.text());
        assertEquals(List.of("recipes.coil"), r.added());
    }

    @Test void ownersEntryWithANewStockNameStays() {
        String mine = BASE + "  coil: {tier: 1, ingredients: {DIRT: 1}}\n";
        StockMerge.Result r = merge(BASE, mine, BASE + "  coil: {tier: 1, ingredients: {wire: 4}}\n");
        assertEquals(mine, r.text());
        assertEquals(Set.of("recipes.coil"), r.kept().keySet());
    }

    @Test void ownersOwnEntryStays() {
        String mine = BASE + "  mi_pieza: {tier: 1, ingredients: {DIRT: 1}, output: rod}\n";
        String text = merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR)).text();
        assertEquals(mine.replace(GEAR, NEW_GEAR), text);
    }

    @Test void topLevelKeysAreEntriesToo() {
        String base = "ticks: 40 # lento\nenergy: 400\nslots: {inputs: 3}\n", mine = "ticks: 20\nenergy: 400\nslots: {inputs: 3}\n";
        StockMerge.Result r = merge(base, mine, "ticks: 60\nenergy: 500\nslots: {inputs: 6}\nimport: smelting\n");
        assertEquals("ticks: 20\nenergy: 500\nslots: {inputs: 6}\nimport: smelting\n", r.text());
        assertEquals(Map.of("ticks", "ticks: 60"), r.kept());
    }

    // ---- el texto

    @Test void untouchedFileIsReplacedWhole() {
        String next = "# Otra cabecera\n" + BASE.replace("# Mesa T1", "# Mesa básica").replace(GEAR, NEW_GEAR);
        assertEquals(next, merge(BASE, BASE, next).text());
        assertEquals(next, merge(BASE, BASE.replace("\n", "\r\n"), next).text().replace("\r\n", "\n"));
    }

    @Test void commentOnlyUpdateOfAnUntouchedFile() {
        String next = "# Otra cabecera\n" + BASE;
        StockMerge.Result r = merge(BASE, BASE, next);
        assertEquals(next, r.text());
        assertTrue(r.changed());
    }

    @Test void commentsAndOrderStay() {
        String mine = """
                # mi servidor
                recipes:
                  wire: {tier: 1, ingredients: {COPPER_INGOT: 1}, amount: 2}
                  # la que más se usa
                  gear: {tier: 1, ingredients: {rod: 2}}

                  # y la varilla
                  rod: {tier: 1, ingredients: {IRON_INGOT: 1}}
                energy:
                  2: 1000
                """;
        assertEquals(mine.replace(GEAR, NEW_GEAR), merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR)).text());
    }

    @Test void inlineCommentOfAnUpdatedEntry() {
        String base = "network:\n  interval-ticks: 10\n  loss-percent: 0       # 0..100\n";
        assertEquals(owned("network:\n  interval-ticks: 10\n  loss-percent: 5 # hasta 100\n"),
                merge(base, owned(base), "network:\n  interval-ticks: 10\n  loss-percent: 5 # hasta 100\n").text());
    }

    @Test void fourSpaceIndentIsKept() {
        String mine = BASE.replace("\n  ", "\n    ");
        String next = BASE.replace(GEAR, NEW_GEAR).replace(WIRE, WIRE + "  coil:\n    tier: 1\n    ingredients: {wire: 4}\n");
        assertEquals(mine.replace("  " + GEAR, "  " + NEW_GEAR) + "    coil:\n      tier: 1\n      ingredients: {wire: 4}\n",
                merge(BASE, mine, next).text());
    }

    @Test void crlfIsKept() {
        String mine = owned(BASE).replace("\n", "\r\n");
        assertEquals(owned(BASE.replace(GEAR, NEW_GEAR)).replace("\n", "\r\n"), merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR)).text());
    }

    @Test void noFinalNewline() {
        String mine = BASE.stripTrailing().replace(GEAR, MY_GEAR);
        assertEquals(BASE.replace(GEAR, MY_GEAR) + "  coil: {tier: 1, ingredients: {wire: 4}}",
                merge(BASE, mine, BASE + "  coil: {tier: 1, ingredients: {wire: 4}}\n").text().stripTrailing());
    }

    @Test void newEntryBringsItsComment() {
        String extra = "  # Mesa T2\n  # con energía\n  motor: {tier: 2, ingredients: {gear: 2}}\n";
        assertEquals(owned(BASE + extra), merge(BASE, owned(BASE), BASE + extra).text().replace("# mío\n" + extra, extra + "# mío\n"));
        assertTrue(merge(BASE, owned(BASE), BASE + extra).text().contains(extra));
    }

    @Test void newEntryGoesAfterItsNeighbour() {
        String coil = "  coil: {tier: 1, ingredients: {wire: 4}}\n", first = "  dust: {tier: 1, ingredients: {COAL: 1}}\n";
        String next = BASE.replace(ROD, first + ROD).replace(WIRE, coil + WIRE);
        String mine = BASE.replace(GEAR, ""); // sin la vecina de delante, va detrás de la anterior; y bajo su comentario, si ya está
        assertEquals(BASE.replace(ROD, first + ROD).replace(GEAR, coil), merge(BASE, mine, next).text());
    }

    @Test void newGroupIsAdded() {
        String base = "materials:\n  gear: 1\n", next = base + "\n# Bloques que se comprimen\ncompression:\n  bases: [dirt]\n";
        StockMerge.Result r = merge(base, owned(base), next);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new StringReader(r.text()));
        assertEquals(List.of("dirt"), y.getStringList("compression.bases"));
        assertTrue(r.text().contains("# Bloques que se comprimen\ncompression:\n"), r.text());
        assertEquals(List.of("compression.bases"), r.added());
    }

    @Test void multiLineEntryIsReplacedWhole() {
        String base = "tiers:\n  1:\n    capacity: 10\n    transfer: 1\n  # segundo\n  2:\n    capacity: 20\n";
        String next = "tiers:\n  1:\n    capacity: 15\n    transfer: 1\n    fluid: 3\n  # segundo\n  2:\n    capacity: 20\n";
        assertEquals(owned(next), merge(base, owned(base), next).text());
    }

    // ---- los límites

    @Test void emptyFlowGroupStaysEmpty() {
        String mine = "energy:\n  2: 1000\nrecipes: {}\n";
        assertEquals(mine, merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR) + "  coil: {tier: 1, ingredients: {wire: 4}}\n").text());
    }

    @Test void deletedGroupOnlyGetsWhatIsNew() {
        String mine = "energy:\n  2: 1000\n";
        String text = merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR) + "  coil: {tier: 1, ingredients: {wire: 4}}\n").text();
        assertEquals(mine + "\nrecipes:\n  coil: {tier: 1, ingredients: {wire: 4}}\n", text);
    }

    @Test void aHeadingLeftOutsideItsGroupIsNotUsed() {
        String base = "materials:\n  gear: 1\n", next = base + "  # Mejoras\n  upgrade: 2\n", mine = "# Mejoras\nmaterials:\n  gear: 1\n";
        assertEquals("# Mejoras\n" + next, merge(base, mine, next).text());
    }

    @Test void aHeadingInsideAnotherEntryIsNotUsed() {
        String base = "tiers:\n  1:\n    # RE\n    capacity: 10\n", next = base + "  # RE\n  2:\n    capacity: 20\n";
        assertEquals(owned(next), merge(base, owned(base), next).text());
    }

    @Test void groupTheStockDropsLeavesNoHeader() {
        String base = "ticks: 1\nenergy:\n  2: 10\n";
        assertEquals("# mío\nticks: 1\n", merge(base, "# mío\n" + base, "ticks: 1\n").text());
        assertEquals("# mío\nticks: 1\nenergy:\n  9: 1\n", merge(base, "# mío\n" + base + "  9: 1\n", "ticks: 1\n").text());
    }

    @Test void blockTurnedIntoAValueIsReplaced() {
        String base = "energy:\n  2: 10\nticks: 1\n";
        assertEquals(owned("energy: 50\nticks: 1\n"), merge(base, owned(base), "energy: 50\nticks: 1\n").text());
        assertEquals(owned(base), merge("energy: 50\nticks: 1\n", owned("energy: 50\nticks: 1\n"), base).text());
    }

    @Test void sameValuesInAnotherStyleIsUntouched() {
        String mine = BASE.replace(GEAR, "  gear:\n    ingredients:\n      rod: 2\n    tier: 1\n");
        assertEquals(BASE.replace(GEAR, NEW_GEAR), merge(BASE, mine, BASE.replace(GEAR, NEW_GEAR)).text());
    }

    @Test void recipeIsNeverMixed() {
        String mine = BASE.replace(WIRE, WIRE.replace("amount: 2", "amount: 5"));
        StockMerge.Result r = merge(BASE, mine, BASE.replace(WIRE, WIRE.replace("COPPER_INGOT: 1", "COPPER_INGOT: 4")));
        assertEquals(mine, r.text());
        assertEquals(Set.of("recipes.wire"), r.kept().keySet());
    }

    @Test void brokenFileGivesNothing() {
        assertTrue(StockMerge.merge(BASE, "recipes:\n  gear: {tier: 1\n", BASE).isEmpty());
        assertTrue(StockMerge.merge(BASE, "- una\n- lista\n", BASE).isEmpty());
    }

    @Test void repeatedKeyGivesNothing() {
        assertTrue(StockMerge.merge(BASE, BASE + GEAR, BASE).isEmpty());
        assertTrue(StockMerge.merge(BASE, BASE + "recipes:\n" + GEAR, BASE).isEmpty());
    }

    @Test void emptyFileIsAnOwnersFile() {
        assertEquals("# nada\n", merge(BASE, "# nada\n", BASE).text());
    }

    @Test void withoutBaseOnlyAdds() {
        String mine = BASE.replace(GEAR, MY_GEAR).replace(ROD, "");
        StockMerge.Result r = merge(null, mine, BASE);
        assertEquals(BASE.replace(GEAR, MY_GEAR), r.text());
        assertEquals(List.of("recipes.rod"), r.added());
        assertEquals(List.of(), r.updated());
    }

    // ---- los archivos de verdad

    private static final Path BASE_DIR = Path.of("src/main/resources"), MACHINES = Path.of("../utilities-machines/src/main/resources");

    private static List<Path> stock() throws IOException {
        List<Path> out = new java.util.ArrayList<>(List.of(BASE_DIR.resolve("materials.yml"), BASE_DIR.resolve("recipes.yml"),
                BASE_DIR.resolve("fluids.yml"), BASE_DIR.resolve("energy.yml"), MACHINES.resolve("recipes.yml")));
        for (Path d : List.of(BASE_DIR.resolve("blocks"), MACHINES.resolve("blocks"))) {
            try (Stream<Path> s = Files.list(d)) {
                s.filter(p -> p.toString().endsWith(".yml")).forEach(out::add);
            }
        }
        return out;
    }

    private static String read(Path p) throws IOException {
        return Files.readString(p, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Test void everyStockFileMergesWithItself() throws IOException {
        List<Path> all = stock();
        assertTrue(all.size() > 60, "solo " + all.size());
        for (Path p : all) {
            String f = read(p);
            for (String base : new String[]{f, null}) {
                StockMerge.Result r = StockMerge.merge(base, owned(f), f).orElseThrow(() -> new AssertionError(p + " no se lee"));
                assertFalse(r.changed(), p.toString());
                assertEquals(owned(f), r.text(), p.toString());
            }
        }
    }

    /** Quitar y volver a traer cada entrada de cada archivo: siempre sale el archivo entero. */
    @Test void anyEntryOfAnyStockFileCanGoAndComeBack() throws IOException {
        for (Path p : stock()) {
            String f = read(p);
            YamlConfiguration all = yaml(f);
            for (String key : all.getKeys(false)) {
                String without = StockMerge.merge(f, owned(f), drop(f, key)).orElseThrow(() -> new AssertionError(p + " " + key + "\n" + drop(f, key))).text();
                assertFalse(yaml(without).contains(key), p + " " + key);
                assertEquals(all.getValues(true).keySet(), yaml(StockMerge.merge(without, without + "# otra\n", f)
                        .orElseThrow(() -> new AssertionError(p + " " + key + "\n" + without)).text()).getValues(true).keySet(), p + " " + key);
            }
        }
    }

    /** Versiones viejas y dueños inventados sobre los archivos de verdad: la fusión sale siempre y respeta la tabla. */
    @Test void randomOldVersionsAndOwnersAlwaysMerge() throws IOException {
        java.util.Random r = new java.util.Random(7);
        List<Path> all = stock();
        for (int i = 0; i < 1500; i++) {
            Path p = all.get(i % all.size());
            String next = read(p), base = shake(next, r, "vieja"), mine = shake(base, r, "mia");
            if (r.nextInt(3) == 0) mine = mine.replace("\n", "\r\n");
            if (r.nextInt(4) == 0) mine = mine.stripTrailing();
            int n = i;
            String m = mine;
            StockMerge.Result got = StockMerge.merge(base, mine, next).orElseThrow(() -> new AssertionError(n + " " + p + "\n--- base\n" + base + "\n--- mío\n" + m));
            Map<String, Object> b = entries(base), o = entries(mine), x = entries(next), want = new java.util.HashMap<>(o);
            for (String k : x.keySet()) if (!b.containsKey(k) ? !o.containsKey(k) : b.get(k).equals(o.get(k))) want.put(k, x.get(k));
            for (String k : b.keySet()) if (!x.containsKey(k) && b.get(k).equals(o.get(k))) want.remove(k);
            assertEquals(want, entries(got.text()), n + " " + p);
        }
    }

    /** Quita, cambia y añade entradas de una línea al azar; los textos de cada autor no coinciden con los del otro. */
    private static String shake(String text, java.util.Random r, String who) {
        StringBuilder out = new StringBuilder();
        for (String l : text.split("\n")) {
            boolean entry = l.matches(" {0,2}[a-z0-9_]+: ([^\\[|>].*)");
            int dice = entry ? r.nextInt(12) : 99;
            if (dice == 0 && l.startsWith("  ")) continue;
            if (dice == 1) l = l.substring(0, l.indexOf(':')) + ": " + who + r.nextInt(3) + " # " + who;
            out.append(l).append('\n');
            if (dice == 2) out.append(l, 0, l.length() - l.stripLeading().length()).append(who).append(r.nextInt(100000)).append(": {a: 1}\n");
            if (dice == 3) out.append("# nota ").append(who).append('\n');
        }
        return out.toString();
    }

    /** Las entradas con su valor, leídas con otro lector que el de la fusión. */
    private static Map<String, Object> entries(String text) {
        Set<String> groups = Set.of("materials", "compression", "recipes", "fluids", "energy", "tiers", "network", "name");
        Map<String, Object> out = new java.util.HashMap<>(), all = new org.yaml.snakeyaml.Yaml().load(text);
        if (all == null) return out;
        ((Map<?, ?>) all).forEach((k, v) -> {
            if (groups.contains(String.valueOf(k)) && (v == null || v instanceof Map<?, ?>)) {
                if (v != null) ((Map<?, ?>) v).forEach((c, x) -> out.put(k + "." + c, String.valueOf(x)));
            } else {
                out.put(String.valueOf(k), String.valueOf(v));
            }
        });
        return out;
    }

    private static YamlConfiguration yaml(String text) {
        return YamlConfiguration.loadConfiguration(new StringReader(text));
    }

    /** El archivo sin las líneas de una clave de primer nivel. */
    private static String drop(String text, String key) {
        StringBuilder out = new StringBuilder();
        boolean in = false;
        for (String l : text.split("\n")) {
            if (l.startsWith(key + ":")) in = true;
            else if (!l.isBlank() && !l.startsWith(" ")) in = false;
            if (!in) out.append(l).append('\n');
        }
        return out.toString();
    }

    private static String old(String name) throws IOException {
        return read(Path.of("src/test/resources/stock/" + name + "-4b2.yml"));
    }

    private static Map<String, Object> plain(ConfigurationSection s) {
        Map<String, Object> out = new java.util.HashMap<>();
        s.getValues(true).forEach((k, v) -> { if (!(v instanceof ConfigurationSection)) out.put(k, v); });
        return out;
    }

    @Test void from4b2Untouched() throws IOException {
        for (String name : List.of("recipes", "materials")) {
            String now = read(BASE_DIR.resolve(name + ".yml"));
            assertEquals(now, merge(old(name), old(name), now).text());
            assertEquals(plain(yaml(now)), plain(yaml(merge(old(name), owned(old(name)), now).text())), name);
        }
    }

    @Test void from4b2WithOwnersChanges() throws IOException {
        String old = old("recipes"), now = read(BASE_DIR.resolve("recipes.yml"));
        String gear = "  gear: {tier: 1, ingredients: {plate_metal: 1, screw: 2}}\n", rod = "  rod: {tier: 1, ingredients: {IRON_INGOT: 1}}\n";
        assertTrue(old.contains(gear) && old.contains(rod));
        String mine = old.replace(gear, "  gear: {tier: 1, ingredients: {DIRT: 1}} # barata\n").replace(rod, "")
                + "  mi_pieza: {tier: 1, ingredients: {DIRT: 2}, output: rod}\n";
        String text = merge(old, mine, now).text();
        YamlConfiguration y = yaml(text), want = yaml(now);
        assertTrue(text.contains("gear: {tier: 1, ingredients: {DIRT: 1}} # barata"));
        assertEquals(1, y.getInt("recipes.gear.ingredients.DIRT"));
        assertFalse(y.contains("recipes.rod"));
        assertEquals("rod", y.getString("recipes.mi_pieza.output"));
        for (String k : want.getConfigurationSection("recipes").getKeys(false)) {
            if (k.equals("gear") || k.equals("rod")) continue;
            assertEquals(plain(want.getConfigurationSection("recipes." + k)), plain(y.getConfigurationSection("recipes." + k)), k);
        }
        assertEquals(want.getConfigurationSection("recipes").getKeys(false).size(), y.getConfigurationSection("recipes").getKeys(false).size());
    }
}
