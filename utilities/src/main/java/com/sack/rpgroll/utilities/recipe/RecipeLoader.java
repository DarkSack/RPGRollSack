package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lee recipes.yml y guarda el registro vigente: las recetas fijas (primera mesa y compresión) más las del archivo.
 * Un archivo ilegible no borra lo anterior. {@code parse} corre en cada lectura, no al construir: así ve los tipos que
 * las expansiones registraron antes de ServerLoadEvent.
 */
public final class RecipeLoader {
    private static final Problem UNREADABLE = new Problem("recipes.yml", "yaml");

    /** El archivo ya leído; {@code error} solo si no se pudo (entonces {@code config} es null). */
    private record Read(RecipesConfig config, Exception error) {
        List<Problem> problems() {
            return config == null ? List.of(UNREADABLE) : config.problems();
        }
    }

    private final File file;
    private final Function<ConfigurationSection, RecipesConfig> parse;
    private final List<UtilRecipe> fixed;
    private final Logger log;
    private volatile RecipeRegistry current;
    private volatile List<Problem> problems = List.of();

    public RecipeLoader(File file, Function<ConfigurationSection, RecipesConfig> parse, List<UtilRecipe> fixed,
                        Logger log) {
        this.file = file;
        this.parse = parse;
        this.fixed = List.copyOf(fixed);
        this.log = log;
        this.current = new RecipeRegistry(this.fixed);
    }

    /** Relee el archivo y deja cada problema en el log, una vez por carga. */
    public void reload() {
        Read read = read();
        problems = read.problems();
        if (read.config == null) {
            log.log(Level.SEVERE, "recipes.yml: no es válido, las recetas de las mesas no cambian: " + read.error.getMessage());
            return;
        }
        List<UtilRecipe> all = new ArrayList<>(fixed);
        all.addAll(read.config.recipes());
        current = new RecipeRegistry(all);
        problems.forEach(p -> log.warning("recipes.yml: '" + p.recipe() + "' se omite (" + p.reason() + ")."));
    }

    /** Valida el archivo tal como está ahora sin tocar el registro ni el log. */
    public List<Problem> check() {
        return read().problems();
    }

    /** Nunca es null: antes de la primera carga, solo las recetas fijas. */
    public RecipeRegistry current() {
        return current;
    }

    /** Los de la última carga. */
    public List<Problem> problems() {
        return problems;
    }

    private Read read() {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(file); // loadConfiguration se tragaría el error y se perderían todas las recetas sin avisar
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            // SnakeYAML lanza sin avisar (!!int foo, claves vacías...): todo eso es un archivo ilegible
            return new Read(null, e);
        }
        // Sin sección, el parser no vería ninguna receta y se perderían todas en silencio; {} explícito sí es válido
        if (!y.isConfigurationSection("recipes")) {
            return new Read(null, new InvalidConfigurationException("falta la sección 'recipes' o no es un mapa"));
        }
        return new Read(parse.apply(y), null);
    }
}
