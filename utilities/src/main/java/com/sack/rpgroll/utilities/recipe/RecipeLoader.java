package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lee recipes.yml y los archivos de las expansiones, y guarda el registro vigente: las recetas fijas (primera mesa y
 * compresión) más las de los archivos. Uno ilegible sigue con su última versión buena y no toca los demás.
 * {@code parse} corre en cada lectura, no al construir: así ve los tipos que las expansiones registraron antes de
 * ServerLoadEvent. Solo en el hilo principal, menos {@link #current()} y {@link #machines()}.
 */
public final class RecipeLoader {
    /** Lo que da la sección con {@code recipes} y {@code machines} de una entrada; lanza si ahora no es válida. */
    @FunctionalInterface
    public interface SourceReader {
        ConfigurationSection read() throws IOException, InvalidConfigurationException;
    }

    /** Una entrada con lo último que se pudo leer de ella. {@code owner} es null en recipes.yml. */
    private static final class Entry {
        private final Plugin owner;
        private final String name;
        private final SourceReader reader;
        private Source good;

        private Entry(Plugin owner, String name, SourceReader reader) {
            this.owner = owner;
            this.name = name;
            this.reader = reader;
        }
    }

    private record Failure(String file, Exception error) {}

    /** Una lectura: {@code sources} sigue el orden de {@link #entries}, con null donde nunca se pudo leer. */
    private record Read(List<Source> sources, List<Failure> failures, RecipesConfig config) {
        List<Problem> problems() {
            List<Problem> out = new ArrayList<>();
            failures.forEach(f -> out.add(new Problem(f.file(), f.file(), "yaml")));
            // Los de una versión vieja no dicen nada del archivo de ahora
            config.problems().stream().filter(p -> failures.stream().noneMatch(f -> f.file().equals(p.file()))).forEach(out::add);
            return List.copyOf(out);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Function<List<Source>, RecipesConfig> parse;
    private final List<UtilRecipe> fixed;
    private final Logger log;
    private volatile RecipeRegistry current;
    private volatile MachineRecipes machines = new MachineRecipes(List.of());
    private volatile List<Problem> problems = List.of();

    public RecipeLoader(File file, Function<List<Source>, RecipesConfig> parse, List<UtilRecipe> fixed, Logger log) {
        this.entries.add(new Entry(null, RecipesConfig.BASE_FILE, () -> load(true, file)));
        this.parse = parse;
        this.fixed = List.copyOf(fixed);
        this.log = log;
        this.current = new RecipeRegistry(this.fixed);
    }

    /** Un archivo de una expansión; cuenta desde la siguiente carga. */
    public void add(Plugin owner, File file) {
        add(owner, owner.getName() + "/" + file.getName(), () -> load(false, file));
    }

    /** Otra fuente de una expansión (los bloques de {@code blocks/}), con su nombre en los avisos; cuenta desde la siguiente carga. */
    public void add(Plugin owner, String name, SourceReader reader) {
        entries.add(new Entry(owner, name, reader));
    }

    /** Los quita desde la siguiente carga; las recetas vigentes no cambian. Dice si tenía alguno. */
    public boolean remove(Plugin owner) {
        return entries.removeIf(e -> e.owner == owner);
    }

    /** Relee los archivos y deja cada problema en el log, una vez por carga. */
    public void reload() {
        Read read = read();
        problems = read.problems();
        read.failures().forEach(f -> log.log(Level.SEVERE, f.file() + ": no es válido, sus recetas no cambian: "
                + f.error().getMessage()));
        problems.stream().filter(p -> !p.reason().equals("yaml"))
                .forEach(p -> log.warning(p.file() + ": '" + p.recipe() + "' se omite (" + p.reason() + ")."));
        if (read.failures().size() == entries.size()) return; // nada nuevo: ni siquiera se rehace el registro
        for (int i = 0; i < entries.size(); i++) entries.get(i).good = read.sources().get(i);
        List<UtilRecipe> all = new ArrayList<>(fixed);
        all.addAll(read.config().recipes());
        current = new RecipeRegistry(all);
        all.addAll(read.config().imported());
        machines = new MachineRecipes(all);
    }

    /** Valida los archivos tal como están ahora sin tocar el registro ni el log. */
    public List<Problem> check() {
        return read().problems();
    }

    /** Nunca es null: antes de la primera carga, solo las recetas fijas. */
    public RecipeRegistry current() {
        return current;
    }

    /** Las que usan las máquinas: las de {@link #current()} más las importadas. */
    public MachineRecipes machines() {
        return machines;
    }

    /** Los de la última carga. */
    public List<Problem> problems() {
        return problems;
    }

    private Read read() {
        List<Source> sources = new ArrayList<>();
        List<Failure> failures = new ArrayList<>();
        for (Entry e : entries) {
            Source s = e.good;
            try {
                s = new Source(e.name, e.reader.read());
            } catch (IOException | InvalidConfigurationException | RuntimeException ex) {
                // SnakeYAML lanza sin avisar (!!int foo, claves vacías...): todo eso es un archivo ilegible
                failures.add(new Failure(e.name, ex));
            }
            sources.add(s);
        }
        List<Source> readable = sources.stream().filter(Objects::nonNull).toList();
        return new Read(sources, failures, readable.isEmpty() ? new RecipesConfig(List.of(), List.of(), List.of())
                : parse.apply(readable));
    }

    private static YamlConfiguration load(boolean base, File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.load(file); // loadConfiguration se tragaría el error y se perderían todas las recetas sin avisar
        // Sin sección, el parser no vería ninguna receta y se perderían todas en silencio; {} explícito sí es válido
        if (base && !y.isConfigurationSection("recipes")) {
            throw new InvalidConfigurationException("falta la sección 'recipes' o no es un mapa");
        }
        for (String s : List.of("recipes", "machines")) {
            if (y.contains(s) && !y.isConfigurationSection(s)) {
                throw new InvalidConfigurationException("la sección '" + s + "' no es un mapa");
            }
        }
        if (!y.contains("recipes") && !y.contains("machines")) {
            throw new InvalidConfigurationException("faltan las secciones 'recipes' y 'machines'");
        }
        return y;
    }
}
