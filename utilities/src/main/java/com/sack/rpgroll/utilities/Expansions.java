package com.sack.rpgroll.utilities;

import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.recipe.RecipeLoader;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/** Los textos y los archivos de recetas que las expansiones añaden. Solo hilo principal. */
final class Expansions {
    private final Map<Plugin, ExpansionTexts> texts = new LinkedHashMap<>();
    /** Los nombres de los archivos de {@code blocks/}: mandan sobre los textos de las expansiones. */
    private ExpansionTexts blocks;
    private final Executor main;
    private final Supplier<RecipeLoader> recipes;
    private final Supplier<String> locale;
    private final Runnable reloadRecipes;
    private boolean serverLoaded;
    private boolean pending;

    /** @param recipes se pide en cada uso: el cargador se crea después que los textos */
    Expansions(Executor main, Supplier<RecipeLoader> recipes, Supplier<String> locale, Runnable reloadRecipes) {
        this.main = main;
        this.recipes = recipes;
        this.locale = locale;
        this.reloadRecipes = reloadRecipes;
    }

    void texts(Plugin owner, ExpansionTexts t) {
        t.reload(locale.get());
        texts.put(owner, t);
    }

    void reloadTexts() {
        String l = locale.get();
        if (blocks != null) blocks.reload(l);
        texts.values().forEach(t -> t.reload(l));
    }

    void blocks(ExpansionTexts t) {
        t.reload(locale.get());
        blocks = t;
    }

    /** El nombre que da un archivo de {@code blocks/} ({@code device.<id>.name}), o null si ninguno lo da. */
    String blockName(String key) {
        if (blocks == null) return null;
        String s = blocks.raw(key);
        return s.equals(key) ? null : s;
    }

    /** El texto de la primera expansión que lo tenga, o la propia clave. */
    String raw(String key, Object... placeholderPairs) {
        if (blocks != null) {
            String s = blocks.raw(key, placeholderPairs);
            if (!s.equals(key)) return s;
        }
        for (ExpansionTexts t : texts.values()) {
            String s = t.raw(key, placeholderPairs);
            if (!s.equals(key)) return s;
        }
        return key;
    }

    void recipes(Plugin owner, File file) {
        recipes.get().add(owner, file);
        reloadSoon();
    }

    void recipes(Plugin owner, String name, RecipeLoader.SourceReader reader) {
        recipes.get().add(owner, name, reader);
        reloadSoon();
    }

    /** Ya están todas las que se habilitan con el servidor: la primera lectura de recetas. */
    void serverLoaded() {
        serverLoaded = true;
        reloadRecipes.run();
    }

    void remove(Plugin owner) {
        boolean hadTexts = texts.remove(owner) != null;
        if (recipes.get().remove(owner) || hadTexts) reloadSoon();
    }

    /** Una sola lectura en la vuelta siguiente, aunque se apunten varias; antes de cargar el servidor, ninguna. */
    void reloadSoon() {
        if (!serverLoaded || pending) return;
        pending = true;
        main.execute(() -> {
            pending = false;
            reloadRecipes.run();
        });
    }
}
