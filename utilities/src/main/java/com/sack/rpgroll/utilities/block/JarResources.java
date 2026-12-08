package com.sack.rpgroll.utilities.block;

import org.bukkit.plugin.Plugin;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Los archivos del jar de un plugin. La lista se lee una vez; el contenido, la primera vez que se abre, y se guarda: cada
 * {@code /rpgu reload} pide el archivo de serie de cada bloque, y el jar que corre no cambia hasta reiniciar.
 */
public final class JarResources {
    private final File jar;
    private final List<String> files;
    private final Map<String, byte[]> read = new ConcurrentHashMap<>();

    public JarResources(File jar) {
        this.jar = jar;
        try (JarFile j = new JarFile(jar)) {
            this.files = j.stream().filter(e -> !e.isDirectory()).map(JarEntry::getName).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("no se puede leer " + jar, e);
        }
    }

    /** El jar del que se cargó la clase principal del plugin. */
    public static JarResources of(Plugin p) {
        try {
            return new JarResources(new File(p.getClass().getProtectionDomain().getCodeSource().getLocation().toURI()));
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Las rutas de archivo que empiezan por {@code prefix}, en orden. */
    public List<String> list(String prefix) {
        return files.stream().filter(f -> f.startsWith(prefix)).toList();
    }

    public boolean has(String path) {
        return files.contains(path);
    }

    public InputStream open(String path) throws IOException {
        byte[] bytes = read.get(path);
        if (bytes == null) {
            try (JarFile j = new JarFile(jar)) {
                JarEntry e = j.getJarEntry(path);
                if (e == null || e.isDirectory()) throw new IOException(path + " no está en " + jar.getName());
                try (InputStream in = j.getInputStream(e)) {
                    bytes = in.readAllBytes();
                }
            }
            read.put(path, bytes);
        }
        return new ByteArrayInputStream(bytes);
    }
}
