package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Cambia los archivos de comerciantes e intercambios: lee, aplica, comprueba con su parser, guarda de una vez y recarga. Si
 * algo falla no toca nada y dice qué es. Hilo principal.
 */
public final class ContentEditor {

    public enum Folder {
        TRADERS(new TraderParser()), TRADES(new TradeParser());

        private final ContentParser<?> parser;

        Folder(ContentParser<?> parser) {
            this.parser = parser;
        }

        private String dir() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Cabe en las columnas de la base; y con «_» delante el archivo no se leería. */
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,39}");

    private final Path data;
    private final Runnable reload;

    public ContentEditor(Path dataFolder, Runnable reload) {
        this.data = dataFolder;
        this.reload = reload;
    }

    /** Vacío = guardado; si no, qué falla. */
    public Optional<String> edit(Folder folder, String id, Consumer<YamlConfiguration> change) {
        return attempt(() -> {
            Path file = find(folder, id);
            YamlConfiguration c = load(file);
            change.accept(c);
            save(folder, id, file, c);
        });
    }

    /** Como {@link #edit}, con un archivo nuevo. */
    public Optional<String> create(Folder folder, String id, Consumer<YamlConfiguration> content) {
        return attempt(() -> {
            if (!ID.matcher(id).matches()) {
                throw new IllegalArgumentException("«" + id + "» no vale como id: minúsculas sin acentos, números, _ y -,"
                        + " 40 como mucho");
            }
            Path file = data.resolve(folder.dir()).resolve(id + ".yml");
            if (Files.exists(file) || search(folder, id).isPresent()) {
                throw new IllegalArgumentException("ya hay uno con el id " + id);
            }
            YamlConfiguration c = new YamlConfiguration();
            c.set("id", id);
            content.accept(c);
            save(folder, id, file, c);
        });
    }

    /** Uno sin intercambios y con cuerpo de aldeano. */
    public Optional<String> createTrader(String id) {
        return create(Folder.TRADERS, id, c -> {
            c.set("display-name", "&6" + id);
            c.set("trades", List.of());
        });
    }

    /** Apagarlo no borra nada: deja de aparecer y de atender hasta que se encienda. */
    public Optional<String> enable(String trader, boolean on) {
        return edit(Folder.TRADERS, trader, c -> c.set("enabled", on ? null : false));
    }

    /** {@code traders/<archivo>.yml}; vacío si ya no está. */
    public Optional<String> file(Folder folder, String id) {
        try {
            return search(folder, id).map(f -> folder.dir() + "/" + f.getFileName());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private interface Step {
        void run() throws Exception;
    }

    private Optional<String> attempt(Step step) {
        try {
            step.run();
        } catch (Exception e) {
            return Optional.of(e.getMessage() == null ? e.toString() : e.getMessage());
        }
        reload.run();
        return Optional.empty();
    }

    private Path find(Folder folder, String id) throws IOException {
        Optional<Path> file = search(folder, id);
        if (file.isPresent()) {
            return file.get();
        }
        for (Path f : files(folder)) { // puede ser justo el que alguien dejó roto
            try {
                load(f);
            } catch (InvalidConfigurationException e) {
                throw new IOException(folder.dir() + "/" + f.getFileName() + " está mal escrito: " + e.getMessage(), e);
            }
        }
        throw new IOException(id + " no tiene archivo en " + folder.dir() + "/");
    }

    private Optional<Path> search(Folder folder, String id) throws IOException {
        // Casi siempre se llama como su id: ese primero, y no hay que leer los demás.
        List<Path> files = files(folder).stream().sorted(Comparator.comparing(
                (Path f) -> !f.getFileName().toString().equalsIgnoreCase(id + ".yml"))).toList();
        for (Path f : files) {
            try {
                if (id.equalsIgnoreCase(load(f).getString("id"))) {
                    return Optional.of(f);
                }
            } catch (InvalidConfigurationException e) {
                // Roto: no se sabe de quién es.
            }
        }
        return Optional.empty();
    }

    /** Los mismos que lee YamlLoader. */
    private List<Path> files(Folder folder) throws IOException {
        try (Stream<Path> files = Files.list(data.resolve(folder.dir()))) {
            return files.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".yml")
                    && !f.getFileName().toString().startsWith("_")).sorted().toList();
        }
    }

    private static YamlConfiguration load(Path file) throws IOException, InvalidConfigurationException {
        return parse(Files.readString(file));
    }

    private static YamlConfiguration parse(String text) throws InvalidConfigurationException {
        YamlConfiguration c = new YamlConfiguration();
        c.options().width(Integer.MAX_VALUE); // sin partir las frases largas en varias líneas
        c.loadFromString(text);
        return c;
    }

    private void save(Folder folder, String id, Path file, YamlConfiguration c) throws Exception {
        String text = c.saveToString();
        if (!folder.parser.parse(parse(text)).id().equals(id)) {
            throw new IllegalArgumentException(id + ": el id no se puede cambiar");
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.writeString(temp, text);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
