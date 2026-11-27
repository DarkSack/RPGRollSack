package com.sack.rpgroll.structures.editor;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Zip de una estructura para llevarla a otro servidor: {@code structures/<id>.yml} y
 * {@code schematics/<lo que diga schematic:>}, con los bytes tal cual.
 */
public final class Exporter {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");
    /** Tope por archivo del zip: un esquemático de nivel 3 cabe de sobra; frena un zip bomba. */
    private static final long MAX_ENTRY = 64L * 1024 * 1024;

    private Exporter() {
    }

    public static void export(File structuresDir, File schematicsDir, String id, File out) throws IOException {
        File yml = new File(structuresDir, id + ".yml");
        if (!ID.matcher(id).matches() || !yml.isFile()) {
            throw new IllegalArgumentException("no existe la estructura " + id);
        }
        String schem = schematicOf(Files.readString(yml.toPath(), StandardCharsets.UTF_8), id);
        File schemFile = new File(schematicsDir, schem);
        if (!inside(schematicsDir.toPath(), schemFile.toPath()) || !schemFile.isFile()) {
            throw new IllegalArgumentException("no existe el esquemático " + schem + " de " + id);
        }
        File parent = out.getAbsoluteFile().getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))) {
            zip.putNextEntry(new ZipEntry("structures/" + id + ".yml"));
            zip.write(Files.readAllBytes(yml.toPath()));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("schematics/" + schem.replace('\\', '/')));
            zip.write(Files.readAllBytes(schemFile.toPath()));
            zip.closeEntry();
        }
    }

    /**
     * Copia el contenido de un zip de {@link #export} y devuelve su id. Todo se comprueba antes de escribir nada:
     * rutas fuera de su carpeta o con {@code ..} → {@link IllegalArgumentException}; un id o un esquemático que ya
     * existe → {@link IllegalStateException} (no se pisa nada).
     */
    public static String importZip(File zip, File structuresDir, File schematicsDir) throws IOException {
        Map<Path, byte[]> files = new LinkedHashMap<>();
        String id = null;
        String yml = null;
        try (ZipFile z = new ZipFile(zip)) {
            for (ZipEntry e : z.stream().toList()) {
                if (e.isDirectory()) {
                    continue;
                }
                String name = e.getName();
                if (name.contains("..") || name.contains("\\") || name.contains(":") || name.startsWith("/")) {
                    throw new IllegalArgumentException("ruta no permitida en el zip: " + name);
                }
                Path target;
                if (name.startsWith("structures/") && name.indexOf('/', 11) < 0 && name.endsWith(".yml")) {
                    if (id != null) {
                        throw new IllegalArgumentException("el zip trae más de una estructura");
                    }
                    id = name.substring(11, name.length() - 4);
                    if (!ID.matcher(id).matches()) {
                        throw new IllegalArgumentException("id no válido en el zip: " + id);
                    }
                    target = structuresDir.toPath().resolve(id + ".yml").normalize();
                    files.put(target, read(z.getInputStream(e), name));
                    yml = new String(files.get(target), StandardCharsets.UTF_8);
                } else if (name.startsWith("schematics/") && name.length() > 11) {
                    target = schematicsDir.toPath().resolve(name.substring(11)).normalize();
                    if (!inside(schematicsDir.toPath(), target)) {
                        throw new IllegalArgumentException("ruta no permitida en el zip: " + name);
                    }
                    files.put(target, read(z.getInputStream(e), name));
                } else {
                    throw new IllegalArgumentException("archivo inesperado en el zip: " + name);
                }
            }
        }
        if (id == null) {
            throw new IllegalArgumentException("el zip no trae ninguna estructura");
        }
        Path schem = schematicsDir.toPath().resolve(schematicOf(yml, id)).normalize();
        if (!inside(schematicsDir.toPath(), schem) || !files.containsKey(schem) || files.size() != 2) {
            throw new IllegalArgumentException("el zip no trae el esquemático que pide " + id);
        }
        for (Path p : files.keySet()) {
            if (Files.exists(p)) {
                throw new IllegalStateException("ya existe " + p.getFileName() + " (estructura " + id
                        + "); bórrala o cámbiale el id antes de importar");
            }
        }
        for (Map.Entry<Path, byte[]> f : files.entrySet()) {
            Files.createDirectories(f.getKey().getParent());
            Files.write(f.getKey(), f.getValue());
        }
        return id;
    }

    private static String schematicOf(String yml, String id) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yml);
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException("YAML ilegible de " + id + ": " + e.getMessage(), e);
        }
        String s = y.getString("schematic", "");
        if (s.isBlank()) {
            throw new IllegalArgumentException(id + " no dice su schematic");
        }
        return s;
    }

    private static byte[] read(InputStream in, String name) throws IOException {
        try (in) {
            byte[] b = in.readNBytes((int) MAX_ENTRY + 1);
            if (b.length > MAX_ENTRY) {
                throw new IllegalArgumentException("archivo demasiado grande en el zip: " + name);
            }
            return b;
        }
    }

    /** {@code f} queda dentro de {@code dir} una vez normalizado. */
    private static boolean inside(Path dir, Path f) {
        Path d = dir.toAbsolutePath().normalize();
        Path n = f.toAbsolutePath().normalize();
        return n.startsWith(d) && !n.equals(d);
    }
}
