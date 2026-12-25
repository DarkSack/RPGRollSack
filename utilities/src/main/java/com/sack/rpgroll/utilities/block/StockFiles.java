package com.sack.rpgroll.utilities.block;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los archivos de datos de un plugin al arrancar: copia los que faltan y, cuando el jar trae otros, lleva lo nuevo a los del
 * servidor con {@link StockMerge}. En {@code .stock/} queda lo último que se entregó de cada uno, para saber qué cambió el
 * dueño. Un archivo que no se puede fusionar no se toca, y se vuelve a intentar en el siguiente arranque.
 */
public final class StockFiles {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    /** Una carpeta por arranque: la clase se carga con el plugin. */
    private static final String BACKUP = "backups/archivos-" + LocalDateTime.now().format(STAMP);
    private static final int SHOWN = 200;

    private final Path folder;
    private final JarResources jar;
    private final String name;
    private final Logger log;

    /** @param name el del plugin, para el log */
    public StockFiles(Path dataFolder, JarResources jar, String name, Logger log) {
        this.folder = dataFolder;
        this.jar = jar;
        this.name = name;
        this.log = log;
    }

    /**
     * El archivo {@code path} del jar, en la misma ruta de la carpeta del plugin. Si el jar no lo trae, no hace nada.
     *
     * @return false si algo falló y queda para el próximo arranque
     */
    public boolean sync(String path) {
        return sync(path, folder.resolve(path));
    }

    /** Como {@link #sync(String)}, con el archivo del servidor en otro sitio. */
    public boolean sync(String path, Path file) {
        if (!jar.has(path)) return true;
        try {
            byte[] next;
            try (InputStream in = jar.open(path)) {
                next = in.readAllBytes();
            }
            Path stock = folder.resolve(".stock").resolve(path);
            if (!Files.exists(file)) {
                write(file, next);
            } else {
                byte[] base = Files.exists(stock) ? Files.readAllBytes(stock) : null;
                if (Arrays.equals(base, next)) return true;
                if (!merge(path, file.toRealPath(), base, next)) return false;
            }
            write(stock, next); // lo último: un corte antes de esto solo repite una fusión que ya no cambia nada
            return true;
        } catch (IOException | RuntimeException e) { // un archivo que falla no puede dejar al servidor sin el plugin
            log.log(Level.WARNING, name + "/" + path + ": no se pudo poner al día; se queda como está.", e);
            return false;
        }
    }

    private boolean merge(String path, Path file, byte[] base, byte[] next) throws IOException {
        String mine = Files.readString(file, StandardCharsets.UTF_8);
        Optional<StockMerge.Result> done = StockMerge.merge(base == null ? null : text(base), mine, text(next));
        if (done.isEmpty()) {
            log.warning(name + "/" + path + ": no se le puede añadir lo de esta versión: el archivo no se lee, repite una clave o "
                    + "está escrito de otra forma. No se ha tocado; se vuelve a intentar en el próximo arranque.");
            return false;
        }
        StockMerge.Result r = done.get();
        if (r.changed()) {
            Path copy = folder.resolve(BACKUP).resolve(path);
            write(copy, Files.readAllBytes(file));
            write(file, r.text().getBytes(StandardCharsets.UTF_8));
            boolean text = r.added().isEmpty() && r.updated().isEmpty() && r.removed().isEmpty();
            log.info(name + "/" + path + ": puesto al día (" + (text ? "solo los comentarios" : "nuevas: " + r.added().size()
                    + ", actualizadas: " + r.updated().size() + ", quitadas: " + r.removed().size()) + "); el de antes está en " + BACKUP);
        }
        r.kept().forEach((entry, text) -> log.info(name + "/" + path + ": se queda tu '" + entry + "'; la de serie ahora es: "
                + (text.length() > SHOWN ? text.substring(0, SHOWN) + "…" : text)));
        return true;
    }

    private static String text(byte[] utf8) {
        return new String(utf8, StandardCharsets.UTF_8);
    }

    /** De una vez y ya en el disco: un corte de luz deja el archivo de antes o el nuevo, nunca medio ni a ceros. */
    private static void write(Path to, byte[] data) throws IOException {
        Files.createDirectories(to.getParent());
        Path tmp = to.resolveSibling("." + to.getFileName() + ".tmp");
        try (FileChannel out = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer left = ByteBuffer.wrap(data);
            while (left.hasRemaining()) out.write(left);
            out.force(true);
        }
        try {
            Files.move(tmp, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
