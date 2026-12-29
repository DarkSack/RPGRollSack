package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.crop.Cross;
import com.sack.rpgroll.cooking.item.VanillaFoods;
import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Shape;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.nutrition.FoodEffect;
import com.sack.rpgroll.cooking.nutrition.NutritionRules;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStreamReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Los ítems y las recetas de la carpeta del plugin. No cambia: recargar crea otro. */
public final class ContentRegistry {

    /** Carpeta → lo que es una entrada que no lo dice. */
    private static final Map<String, ItemKind> FOLDERS = new LinkedHashMap<>();
    private static final String LOOSE_RECIPES = "recipes";
    private static final String CROPS = "crops";
    private static final String GARDEN = "crops/_garden.yml";
    /** Cada receta cerrada tiene su página, con este prefijo. */
    private static final String PAGE = "page_";
    private static final Map<String, String> PAGES = Map.of("es", "Receta: ", "en", "Recipe: ", "pt_BR", "Receita: ");
    /** Los que empiezan por «_» no se cargan, salvo estos. */
    private static final Set<String> LOADED = Set.of("_raw.yml", "_seeds.yml");

    static {
        FOLDERS.put("ingredients", ItemKind.PREP);
        FOLDERS.put("foods", ItemKind.FOOD);
        FOLDERS.put("utensils", ItemKind.UTENSIL);
        FOLDERS.put("stations", ItemKind.STATION);
    }

    private final Map<String, CookItem> items;
    private final Map<String, Recipe> recipes;
    private final Map<String, Crop> crops;
    private final Map<ItemRef, List<Recipe>> producing = new HashMap<>();
    private final Map<ItemRef, List<Recipe>> using = new HashMap<>();
    private final List<Shape> crafts;
    private final ConfigurationSection heat;
    private final ConfigurationSection fuel;
    private final List<Problem> problems;
    private final NutritionRules nutrition;
    private final Map<String, FoodEffect> effects;
    private final Map<String, Challenge> challenges;
    private final Set<String> climbers;
    private final List<Cross> crosses;

    private ContentRegistry(Map<String, CookItem> items, Map<String, Recipe> recipes, Map<String, Crop> crops, List<Shape> crafts,
            ConfigurationSection heat, ConfigurationSection fuel, NutritionRules nutrition, Map<String, FoodEffect> effects,
            Map<String, Challenge> challenges, Set<String> climbers, List<Cross> crosses, List<Problem> problems) {
        this.climbers = Set.copyOf(climbers);
        this.crosses = List.copyOf(crosses);
        this.challenges = Collections.unmodifiableMap(challenges);
        this.nutrition = nutrition;
        this.effects = Collections.unmodifiableMap(effects);
        this.crafts = List.copyOf(crafts);
        this.crops = Collections.unmodifiableMap(crops);
        this.heat = heat;
        this.fuel = fuel;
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
        return load(folder, external, List.of());
    }

    /** @param server lo que dan las recetas del servidor, para avisar de las vueltas que regalan ítems */
    public static ContentRegistry load(Path folder, Predicate<ItemRef> external, Collection<GainCheck.Edge> server) {
        return new Loader(folder, external).load(server);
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

    public Optional<Crop> crop(String id) {
        return Optional.ofNullable(crops.get(id));
    }

    /** Los cultivos que ganan con un enrejado. */
    public Set<String> climbers() {
        return climbers;
    }

    public List<Cross> crosses() {
        return crosses;
    }

    public Collection<Crop> crops() {
        return crops.values();
    }

    /** El cultivo que sale de esa semilla. */
    public Optional<Crop> cropOf(ItemRef seed) {
        return crops.values().stream().filter(c -> c.seed().equals(seed)).findFirst();
    }

    /** El cultivo que lo da. */
    public Optional<Crop> cropGiving(ItemRef item) {
        return crops.values().stream().filter(c -> c.item().equals(item)).findFirst();
    }

    /** Las recetas de la mesa de crafteo. */
    public List<Shape> crafts() {
        return crafts;
    }

    /** Lo de {@code stations/_heat.yml}. */
    public ConfigurationSection heat() {
        return heat;
    }

    /** Lo de {@code stations/_fuel.yml}. */
    public ConfigurationSection fuel() {
        return fuel;
    }

    /** Lo de {@code nutrition.yml}. */
    public NutritionRules nutrition() {
        return nutrition;
    }

    public Collection<FoodEffect> effects() {
        return effects.values();
    }

    public Optional<FoodEffect> effect(String id) {
        return Optional.ofNullable(id).map(effects::get);
    }

    /** Los de {@code challenges.yml}, en su orden. */
    public Collection<Challenge> challenges() {
        return challenges.values();
    }

    public Optional<Challenge> challenge(String id) {
        return Optional.ofNullable(id).map(challenges::get);
    }

    /** El plato que enseña esa página de receta. */
    public Optional<Recipe> taughtBy(CookItem page) {
        return page.kind() == ItemKind.PAGE ? recipe(page.id().substring(PAGE.length())) : Optional.empty();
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
        private final Map<String, Crop> crops = new LinkedHashMap<>();
        private final Map<String, ConfigurationSection> inline = new LinkedHashMap<>();
        private final List<Shape> crafts = new ArrayList<>();
        private final List<Problem> problems = new ArrayList<>();
        private final Map<String, FoodEffect> effects = new LinkedHashMap<>();
        private final Map<String, Challenge> challenges = new LinkedHashMap<>();
        private final Set<String> climbers = new HashSet<>();
        private final List<Cross> crosses = new ArrayList<>();
        private ContentParser parser;

        private Loader(Path folder, Predicate<ItemRef> external) {
            this.folder = folder;
            this.external = external;
        }

        private ContentRegistry load(Collection<GainCheck.Edge> server) {
            parser = new ContentParser(tags());
            String foods = file("config.yml").getString("vanilla-foods", "keep");
            if (!VanillaFoods.known(foods)) {
                problems.add(Problem.warning("config.yml", "vanilla_foods", foods));
            }
            YamlConfiguration given = file("effects.yml");
            given.getKeys(false).forEach(id -> guard(id, () -> {
                if (!given.isConfigurationSection(id)) {
                    throw new ContentParser.Invalid("section", "effects.yml");
                }
                effects.put(id, NutritionParser.effect(id, given.getConfigurationSection(id)));
            }));
            FOLDERS.forEach((name, kind) -> each(name, (id, s) -> {
                if (items.containsKey(id)) {
                    throw new ContentParser.Invalid("duplicate", id);
                }
                CookItem item = parser.item(id, s, kind);
                if (item.effect() != null && !effects.containsKey(item.effect())) {
                    problems.add(Problem.error(id, "effect", item.effect()));
                    item = item.withoutEffect();
                }
                items.put(id, item);
                if (s.isConfigurationSection("recipe")) {
                    inline.put(id, s.getConfigurationSection("recipe"));
                }
                if (s.contains("craft")) {
                    guard(id, () -> crafts.add(parser.craft(id, s.getConfigurationSection("craft"))));
                }
            }));
            inline.forEach((id, s) -> guard(id, () -> addRecipe(id, s, items.get(id).ref())));
            each(LOOSE_RECIPES, (id, s) -> addRecipe(id, s, ContentParser.ref(s.getString("output"), "output")));
            each(CROPS, this::addCrop);
            garden();
            validate();
            addChallenges();
            checkUnlocks();
            warnGains(server);
            NutritionRules nutrition = NutritionParser.rules(file("nutrition.yml"), problems::add);
            return new ContentRegistry(items, recipes, crops, crafts, heat(), fuel(), nutrition, effects, challenges, climbers, crosses, problems);
        }

        /** Las trepadoras y los cruces. Lo mal escrito se avisa y se salta. */
        private void garden() {
            YamlConfiguration yaml = file(GARDEN);
            yaml.getStringList("climbers").forEach(id -> guard(GARDEN, () -> climbers.add(known(id))));
            for (Map<?, ?> row : yaml.getMapList("crosses")) {
                guard(GARDEN, () -> {
                    if (!(row.get("parents") instanceof List<?> parents) || parents.size() != 2
                            || !(row.get("chance") instanceof Number chance) || !(chance.doubleValue() > 0 && chance.doubleValue() <= 1)) {
                        throw new ContentParser.Invalid("cross", row);
                    }
                    crosses.add(new Cross(known(parents.get(0)), known(parents.get(1)), known(row.get("gives")), chance.doubleValue()));
                });
            }
        }

        private String known(Object crop) throws ContentParser.Invalid {
            if (!crops.containsKey(String.valueOf(crop))) {
                throw new ContentParser.Invalid("cross", crop);
            }
            return String.valueOf(crop);
        }

        private void addChallenges() {
            YamlConfiguration yaml = file("challenges.yml");
            yaml.getKeys(false).forEach(id -> guard(id, () -> {
                if (!yaml.isConfigurationSection(id)) {
                    throw new ContentParser.Invalid("section", "challenges.yml");
                }
                Challenge challenge = ContentParser.challenge(id, yaml.getConfigurationSection(id));
                if (challenge.dish() != null && !recipes.containsKey(challenge.dish())) {
                    throw new ContentParser.Invalid("challenge", challenge.dish());
                }
                challenges.put(id, challenge);
            }));
        }

        /** Una receta que pide algo imposible queda abierta: mejor de más que perdida para siempre. */
        private void checkUnlocks() {
            for (Recipe r : List.copyOf(recipes.values())) {
                if (r.unlock() == null) {
                    continue;
                }
                String bad = impossible(r);
                if (bad != null) {
                    problems.add(Problem.warning(r.id(), "unlock", bad));
                    recipes.put(r.id(), r.withoutUnlock());
                } else if (items.get(r.id()) instanceof CookItem dish) {
                    Map<String, String> names = new HashMap<>();
                    PAGES.forEach((language, start) -> names.put(language, start + dish.name(language)));
                    items.putIfAbsent(PAGE + r.id(), CookItem.page(PAGE + r.id(), names));
                }
            }
        }

        /** Lo que pide y no se puede cumplir, o null: algo que no existe, o un plato que al final se pide a sí mismo. */
        private String impossible(Recipe r) {
            Set<String> seen = new HashSet<>(Set.of(r.id()));
            for (Recipe at = r; at != null && at.unlock() != null; ) {
                Challenge challenge = challenges.get(at.unlock().challenge());
                if (at.unlock().challenge() != null && challenge == null) {
                    return at.unlock().challenge();
                }
                for (String needed : Arrays.asList(at.unlock().dish(), challenge == null ? null : challenge.dish())) {
                    if (needed != null && (!recipes.containsKey(needed) || seen.contains(needed))) {
                        return needed;
                    }
                }
                String next = at.unlock().dish() != null ? at.unlock().dish() : challenge == null ? null : challenge.dish();
                at = next == null ? null : recipes.get(next);
                if (next != null) {
                    seen.add(next);
                }
            }
            return null;
        }

        private ConfigurationSection heat() {
            YamlConfiguration yaml = table("_heat.yml");
            for (String level : yaml.getKeys(false)) {
                if (Arrays.stream(Heat.values()).noneMatch(h -> h.name().equalsIgnoreCase(level))) {
                    problems.add(Problem.error("stations/_heat.yml", "heat", level));
                }
                yaml.getStringList(level).forEach(name -> material("stations/_heat.yml", name, true));
            }
            return yaml;
        }

        /** Las listas de Minecraft, {@code #logs}, solo las conoce el servidor: las mira quien las usa. */
        private ConfigurationSection fuel() {
            YamlConfiguration yaml = table("_fuel.yml");
            yaml.getKeys(false).forEach(name -> material("stations/_fuel.yml", name, yaml.getInt(name) > 0));
            return yaml;
        }

        private void material(String file, String name, boolean valid) {
            if (!valid || !name.startsWith("#") && Material.getMaterial(name.toUpperCase(Locale.ROOT)) == null) {
                problems.add(Problem.error(file, "material", name));
            }
        }

        private YamlConfiguration table(String name) {
            return file("stations/" + name);
        }

        /** Vacío si no está o no se puede leer. */
        private YamlConfiguration file(String name) {
            Path file = folder.resolve(name);
            YamlConfiguration yaml = Files.exists(file) ? read(file) : null;
            return yaml == null ? new YamlConfiguration() : yaml;
        }

        private void warnGains(Collection<GainCheck.Edge> server) {
            List<GainCheck.Edge> ours = new ArrayList<>();
            for (Recipe r : recipes.values()) {
                r.parts().forEach(p -> p.options().forEach(in -> {
                    ours.add(edge(in, r.output(), r.amount(), p.amount()));
                    if (r.byproduct() != null) {
                        ours.add(edge(in, r.byproduct(), r.byproductAmount(), p.amount()));
                    }
                }));
            }
            for (Shape shape : crafts) {
                String all = String.join("", shape.rows());
                shape.keys().forEach((letter, in) -> ours.add(edge(in, ItemRef.own(shape.item()), shape.amount(),
                        (int) all.chars().filter(c -> c == letter).count())));
            }
            for (List<String> loop : GainCheck.gains(ours, server)) {
                problems.add(Problem.warning(loop.getFirst(), "gain", String.join(" → ", loop) + " → " + loop.getFirst()));
            }
        }

        private static GainCheck.Edge edge(ItemRef in, ItemRef out, int made, int spent) {
            return new GainCheck.Edge(in.toString(), out.toString(), (double) made / spent);
        }

        private void addCrop(String id, ConfigurationSection s) throws ContentParser.Invalid {
            if (crops.containsKey(id)) {
                throw new ContentParser.Invalid("duplicate", id);
            }
            Crop crop = parser.crop(id, s);
            if (!(crop.item().isOwn() ? items.containsKey(crop.item().id()) : external.test(crop.item()))) {
                throw new ContentParser.Invalid("crop", "item");
            }
            CookItem seed = crop.seed().isOwn() ? items.get(crop.seed().id()) : null;
            if (seed == null || seed.kind() != ItemKind.SEED) {
                throw new ContentParser.Invalid("seed", crop.seed());
            }
            crops.put(id, crop);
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
            crafts.removeIf(shape -> {
                List<ItemRef> unknown = shape.keys().values().stream()
                        .filter(ref -> ref.isOwn() ? !items.containsKey(ref.id()) : !external.test(ref)).toList();
                if (!unknown.isEmpty()) {
                    problems.add(Problem.error(shape.item(), "missing", unknown.getFirst()));
                }
                return !unknown.isEmpty();
            });
        }

        /** Las listas de _tags.yml. Si a uno editado le falta una que se usa, vale la del jar y se avisa. */
        private Function<String, List<ItemRef>> tags() {
            Path file = folder.resolve("ingredients/_tags.yml");
            YamlConfiguration yaml = Files.exists(file) ? read(file) : null;
            Map<String, List<ItemRef>> tags = yaml == null ? Map.of() : tags(yaml);
            if (yaml == null) {
                return name -> tags.getOrDefault(name, List.of());
            }
            Map<String, List<ItemRef>> ours = tags(bundledTags());
            Set<String> told = new HashSet<>();
            return name -> {
                if (!tags.containsKey(name) && ours.containsKey(name) && told.add(name)) {
                    problems.add(Problem.warning("ingredients/_tags.yml", "tag_default", name));
                }
                return tags.getOrDefault(name, ours.getOrDefault(name, List.of()));
            };
        }

        private static YamlConfiguration bundledTags() {
            try (Reader in = new InputStreamReader(ContentRegistry.class.getResourceAsStream("/ingredients/_tags.yml"), StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private Map<String, List<ItemRef>> tags(YamlConfiguration yaml) {
            Map<String, List<ItemRef>> tags = new HashMap<>();
            for (String tag : yaml.getKeys(false)) {
                guard(tag, () -> {
                    List<ItemRef> refs = new ArrayList<>();
                    for (String text : yaml.getStringList(tag)) {
                        refs.add(ContentParser.ref(text, "tag"));
                    }
                    tags.put(tag, refs);
                });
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
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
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
                    return name.endsWith(".yml") && (!name.startsWith("_") || LOADED.contains(name));
                }).sorted().collect(Collectors.toList());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
