package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Los ítems y las recetas de la carpeta del plugin. No cambia: recargar crea otro. */
public final class ContentRegistry {

    /** Carpeta → lo que es una entrada que no lo dice. */
    private static final Map<String, ItemKind> FOLDERS = new LinkedHashMap<>();
    private static final String LOOSE_RECIPES = "recipes";
    /** Los que empiezan por «_» no se cargan, salvo este. */
    private static final String RAW_FILE = "_raw.yml";

    static {
        FOLDERS.put("ingredients", ItemKind.PREP);
        FOLDERS.put("foods", ItemKind.FOOD);
        FOLDERS.put("utensils", ItemKind.UTENSIL);
        FOLDERS.put("stations", ItemKind.STATION);
    }

    private final Map<String, CookItem> items;
    private final Map<String, Recipe> recipes;
    private final Map<ItemRef, List<Recipe>> producing = new HashMap<>();
    private final Map<ItemRef, List<Recipe>> using = new HashMap<>();
    private final List<Problem> problems;

    private ContentRegistry(Map<String, CookItem> items, Map<String, Recipe> recipes, List<Problem> problems) {
        this.items = Collections.unmodifiableMap(items);
        this.recipes = Collections.unmodifiableMap(recipes);
        this.problems = List.copyOf(problems);
        for (Recipe r : recipes.values()) {
            producing.computeIfAbsent(r.output(), k -> new ArrayList<>()).add(r);
            if (r.byproduct() != null && !r.byproduct().equals(r.output())) {
                producing.computeIfAbsent(r.byproduct(), k -> new ArrayList<>()).add(r);
            }
            r.parts().stream().flatMap(p -> p.options().stream()).distinct()
                    .forEach(in -> using.computeIfAbsent(in, k -> new ArrayList<>()).add(r));
        }
    }

    /** @param external si existe un ítem que no es de Cooking (de Minecraft o de otro módulo) */
    public static ContentRegistry load(Path folder, Predicate<ItemRef> external) {
        return new Loader(folder, external).load();
    }

    public Optional<CookItem> item(String id) {
        return Optional.ofNullable(items.get(id));
    }

    public Optional<CookItem> item(ItemRef ref) {
        return ref.isOwn() ? item(ref.id()) : Optional.empty();
    }

    public Collection<CookItem> items() {
        return items.values();
    }

    public Optional<Recipe> recipe(String id) {
        return Optional.ofNullable(recipes.get(id));
    }

    public Collection<Recipe> recipes() {
        return recipes.values();
    }

    public List<Recipe> recipesAt(StationKind station) {
        return recipes.values().stream().filter(r -> r.station() == station).toList();
    }

    /** Las recetas que lo dan; las que lo dan como resultado, antes que las que lo dejan de sobra. */
    public List<Recipe> producing(ItemRef ref) {
        List<Recipe> out = new ArrayList<>(producing.getOrDefault(ref, List.of()));
        out.sort((a, b) -> Boolean.compare(!a.output().equals(ref), !b.output().equals(ref)));
        return out;
    }

    public List<Recipe> using(ItemRef ref) {
        return List.copyOf(using.getOrDefault(ref, List.of()));
    }

    public List<Problem> problems() {
        return problems;
    }

    /** Lee la carpeta una vez. */
    private static final class Loader {

        private final Path folder;
        private final Predicate<ItemRef> external;
        private final Map<String, CookItem> items = new LinkedHashMap<>();
        private final Map<String, Recipe> recipes = new LinkedHashMap<>();
        private final Map<String, ConfigurationSection> inline = new LinkedHashMap<>();
        private final List<Problem> problems = new ArrayList<>();
        private ContentParser parser;

        private Loader(Path folder, Predicate<ItemRef> external) {
            this.folder = folder;
            this.external = external;
        }

        private ContentRegistry load() {
            parser = new ContentParser(tags());
            FOLDERS.forEach((name, kind) -> each(name, (id, s) -> {
                if (items.containsKey(id)) {
                    throw new ContentParser.Invalid("duplicate", id);
                }
                items.put(id, parser.item(id, s, kind));
                if (s.isConfigurationSection("recipe")) {
                    inline.put(id, s.getConfigurationSection("recipe"));
                }
            }));
            inline.forEach((id, s) -> guard(id, () -> addRecipe(id, s, items.get(id).ref())));
            each(LOOSE_RECIPES, (id, s) -> addRecipe(id, s, ContentParser.ref(s.getString("output"), "output")));
            validate();
            return new ContentRegistry(items, recipes, problems);
        }

        private void addRecipe(String id, ConfigurationSection s, ItemRef output) throws ContentParser.Invalid {
            if (recipes.containsKey(id)) {
                throw new ContentParser.Invalid("duplicate", id);
            }
            CookItem item = output.isOwn() ? items.get(output.id()) : null;
            if (item == null && !external.test(output)) {
                throw new ContentParser.Invalid("output", output);
            }
            Recipe r = parser.recipe(id, s, output, item == null ? null : item.vessel());
            if (r.utensil() != null && items.values().stream().noneMatch(i -> r.utensil().equals(i.utensil()))) {
                throw new ContentParser.Invalid("utensil", r.utensil());
            }
            recipes.put(id, r);
        }

        /** Quita las recetas que no se pueden hacer y, de las demás, las alternativas que no existen. */
        private void validate() {
            Predicate<ItemRef> exists = ref -> external.test(ref)
                    || ref.isOwn() && items.containsKey(ref.id()) && items.get(ref.id()).kind().obtainable();
            List<Problem> found = RecipeValidator.check(recipes.values(), exists,
                    ref -> !ref.isOwn() || !items.containsKey(ref.id()) || items.get(ref.id()).kind() != ItemKind.PREP);
            problems.addAll(found);
            found.stream().filter(p -> p.level() == Problem.Level.ERROR).forEach(p -> recipes.remove(p.where()));
            Set<ItemRef> made = RecipeValidator.made(recipes.values());
            recipes.replaceAll((id, r) -> r.withParts(r.parts().stream().map(p -> new Part(
                    p.options().stream().filter(o -> made.contains(o) || exists.test(o)).toList(), p.amount())).toList()));
        }

        private Map<String, List<ItemRef>> tags() {
            Map<String, List<ItemRef>> tags = new HashMap<>();
            Path file = folder.resolve("ingredients/_tags.yml");
            YamlConfiguration yaml = Files.exists(file) ? read(file) : null;
            if (yaml != null) {
                for (String tag : yaml.getKeys(false)) {
                    guard(tag, () -> {
                        List<ItemRef> refs = new ArrayList<>();
                        for (String text : yaml.getStringList(tag)) {
                            refs.add(ContentParser.ref(text, "tag"));
                        }
                        tags.put(tag, refs);
                    });
                }
            }
            return tags;
        }

        private interface Entry {
            void accept(String id, ConfigurationSection section) throws ContentParser.Invalid;
        }

        private interface Step {
            void run() throws ContentParser.Invalid;
        }

        private void each(String name, Entry entry) {
            for (Path file : files(folder.resolve(name))) {
                YamlConfiguration yaml = read(file);
                if (yaml == null) {
                    continue;
                }
                for (String id : yaml.getKeys(false)) {
                    guard(id, () -> {
                        if (!yaml.isConfigurationSection(id)) {
                            throw new ContentParser.Invalid("section", folder.relativize(file));
                        }
                        entry.accept(id, yaml.getConfigurationSection(id));
                    });
                }
            }
        }

        private void guard(String where, Step step) {
            try {
                step.run();
            } catch (ContentParser.Invalid e) {
                problems.add(Problem.error(where, e.key, e.args));
            }
        }

        private YamlConfiguration read(Path file) {
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.load(file.toFile());
                return yaml;
            } catch (IOException | InvalidConfigurationException e) {
                problems.add(Problem.error(folder.relativize(file).toString().replace('\\', '/'), "yaml",
                        String.valueOf(e.getMessage()).lines().findFirst().orElse("")));
                return null;
            }
        }

        private static List<Path> files(Path dir) {
            if (!Files.isDirectory(dir)) {
                return List.of();
            }
            try (Stream<Path> walk = Files.walk(dir)) {
                return walk.filter(p -> {
                    String name = p.getFileName().toString();
                    return name.endsWith(".yml") && (!name.startsWith("_") || name.equals(RAW_FILE));
                }).sorted().collect(Collectors.toList());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
