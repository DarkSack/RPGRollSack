package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * La carpeta {@code blocks/} de un plugin: un archivo por bloque, con subcarpetas. Los del jar se copian una sola vez: la
 * lista {@code .copied} guarda los ids ya entregados, para que una actualización no devuelva un bloque que el dueño borró. Los
 * que siguen en la carpeta reciben lo nuevo con {@link StockFiles}.
 */
public final class BlockFolder {
    static final String COPIED = ".copied";
    private static final String JAR_DIR = "blocks/";
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final String HEADER = """
            # Bloques de serie que ya se copiaron a esta carpeta. Uno que borres no vuelve con las actualizaciones.
            # Para recuperarlo, quita aquí su línea y reinicia el servidor; si borras este archivo, vuelven todos.
            """;

    /** Un archivo de bloque; {@code path} es relativo a la carpeta y con {@code /}. */
    public record Found(String id, File file, String path) {}

    /** Los archivos válidos en orden de ruta, y los que se omiten con su motivo ({@code file} es la ruta relativa). */
    public record Scan(List<Found> files, List<Problem> problems) {}

    private BlockFolder() {}

    /**
     * Copia los bloques del jar que nunca se entregaron y no existen ya en la carpeta, y pone al día los que existen, estén en
     * la subcarpeta que estén; estos también quedan en {@code .copied}. Devuelve los ids copiados.
     */
    public static List<String> syncDefaults(File folder, JarResources jar, StockFiles stock) throws IOException {
        Path root = folder.toPath();
        Files.createDirectories(root);
        Set<String> copied = readCopied(root.resolve(COPIED));
        Map<String, Path> present = new HashMap<>();
        scan(folder).files().forEach(f -> present.put(f.id(), f.file().toPath()));
        List<String> done = new ArrayList<>();
        for (String path : jar.list(JAR_DIR)) {
            String rel = path.substring(JAR_DIR.length());
            String id = id(rel);
            if (id == null || !ID.matcher(id).matches()) continue;
            if (present.containsKey(id)) {
                copied.add(id);
                stock.sync(path, present.get(id));
                continue;
            }
            if (!copied.add(id)) continue;
            if (stock.sync(path, root.resolve(rel))) done.add(id);
            else copied.remove(id); // no llegó: que no cuente como uno que borró el dueño
        }
        StringBuilder out = new StringBuilder(HEADER);
        new TreeSet<>(copied).forEach(id -> out.append(id).append('\n'));
        Path list = root.resolve(COPIED);
        byte[] text = out.toString().getBytes(StandardCharsets.UTF_8);
        if (!Files.exists(list) || !Arrays.equals(Files.readAllBytes(list), text)) StockFiles.write(list, text);
        return done;
    }

    /** Todos los {@code *.yml} de la carpeta y sus subcarpetas, salvo los que empiezan por punto, en orden de ruta. */
    public static Scan scan(File folder) {
        Path root = folder.toPath();
        if (!Files.isDirectory(root)) return new Scan(List.of(), List.of());
        List<String> paths;
        try (Stream<Path> s = Files.walk(root)) {
            paths = s.filter(Files::isRegularFile).map(p -> root.relativize(p).toString().replace('\\', '/'))
                    .filter(p -> id(p) != null).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Found> files = new ArrayList<>();
        List<Problem> problems = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (String p : paths) {
            String id = id(p);
            if (!ID.matcher(id).matches()) {
                problems.add(new Problem(p, id, "id"));
            } else if (!ids.add(id)) {
                problems.add(new Problem(p, id, "duplicate"));
            } else {
                files.add(new Found(id, root.resolve(p).toFile(), p));
            }
        }
        return new Scan(List.copyOf(files), List.copyOf(problems));
    }

    /** El id de una ruta {@code a/b/<id>.yml}, o null si no es un archivo de bloque. */
    private static String id(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.startsWith(".") || !name.endsWith(".yml")) return null;
        return name.substring(0, name.length() - 4);
    }

    private static Set<String> readCopied(Path p) throws IOException {
        Set<String> out = new HashSet<>();
        if (!Files.exists(p)) return out;
        for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
            String l = line.strip();
            if (!l.isEmpty() && !l.startsWith("#")) out.add(l);
        }
        return out;
    }
}
