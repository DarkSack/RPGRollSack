package com.sack.rpgroll.dungeons.natural.datapack;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.util.AtomicFiles;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Logger;

/**
 * Escribe el datapack de las ruinas naturales sin dejarlo nunca incoherente: no borra archivos de ningún id. Una
 * ruina retirada o que ya no se puede escribir conserva sus archivos con la etiqueta de biomas vacía, así deja de
 * salir sin que los chunks ya generados pierdan su referencia (diseño §9).
 */
public final class DatapackInstaller {

    /** {@code template} es null si {@code !writable}. */
    public record Entry(NaturalDefinition natural, boolean active, boolean writable, byte[] template) {
    }

    public record Result(boolean changed, boolean firstInstall, Set<String> written, Set<String> retired) {
    }

    private static final String MANIFEST = "manifest.yml";
    private static final String IDS = "ids";

    private final Path dir;
    private final Logger logger;
    /** Hashes del manifiesto al arrancar; null hasta el primer {@link #install}. */
    private Map<String, String> boot;
    private boolean bootHadManifest;
    private final Map<String, String> current = new TreeMap<>();

    public DatapackInstaller(Path datapackDir, Logger logger) {
        this.dir = datapackDir;
        this.logger = logger;
    }

    public Result install(List<Entry> entries) throws IOException {
        if (boot == null) {
            boot = readManifest();
            current.putAll(boot);
        }
        writeIfChanged(dir.resolve("pack.mcmeta"), DatapackContent.PACK_MCMETA.getBytes(StandardCharsets.UTF_8));

        Set<String> written = new TreeSet<>();
        Set<String> seen = new HashSet<>();
        for (Entry entry : entries) {
            String id = entry.natural().id();
            if (!DatapackContent.SAFE_ID.matcher(id).matches()) {
                logger.warning("Ruina natural con id no válido para el datapack, no se escribe: " + id);
                continue;
            }
            seen.add(id);
            if (entry.writable()) {
                for (Map.Entry<String, byte[]> file
                        : DatapackContent.filesFor(entry.natural(), entry.active(), entry.template()).entrySet()) {
                    writeIfChanged(dir.resolve(file.getKey()), file.getValue());
                }
                written.add(id);
            } else if (current.containsKey(id)) {
                emptyBiomeTag(id);
            } else {
                continue;
            }
            current.put(id, hash(id));
        }

        Set<String> retired = new TreeSet<>();
        for (String id : List.copyOf(current.keySet())) {
            if (!seen.contains(id)) {
                emptyBiomeTag(id);
                current.put(id, hash(id));
                retired.add(id);
            }
        }
        writeIfChanged(dir.resolve(MANIFEST), manifest());
        return new Result(!current.equals(boot), !bootHadManifest, written, retired);
    }

    /** True si los archivos de {@code id} cambiaron desde que arrancó el servidor: hace falta reiniciar. */
    public boolean pendingRestart(String id) {
        return boot != null && !Objects.equals(boot.get(id), current.get(id));
    }

    private void emptyBiomeTag(String id) throws IOException {
        writeIfChanged(dir.resolve(DatapackContent.biomeTagPath(id)), DatapackContent.biomeTag(List.of()));
    }

    private Map<String, String> readManifest() throws IOException {
        Map<String, String> hashes = new TreeMap<>();
        Path file = dir.resolve(MANIFEST);
        bootHadManifest = Files.isRegularFile(file);
        if (!bootHadManifest) {
            return hashes;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('/');
        try {
            yaml.loadFromString(Files.readString(file));
        } catch (InvalidConfigurationException e) {
            // Sin manifiesto fiable todo cuenta como cambiado: a lo sumo se pide un reinicio de más.
            logger.warning("manifest.yml del datapack ilegible, se reescribe: " + e.getMessage());
            return hashes;
        }
        ConfigurationSection ids = yaml.getConfigurationSection(IDS);
        if (ids != null) {
            for (String id : ids.getKeys(false)) {
                hashes.put(id, ids.getString(id, ""));
            }
        }
        return hashes;
    }

    private byte[] manifest() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('/');
        yaml.createSection(IDS);
        current.forEach((id, hash) -> yaml.set(IDS + "/" + id, hash));
        return yaml.saveToString().getBytes(StandardCharsets.UTF_8);
    }

    /** SHA-256 de los archivos de {@code id} tal como están en disco, en orden de ruta. */
    private String hash(String id) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        for (String path : DatapackContent.pathsFor(id)) {
            digest.update(path.getBytes(StandardCharsets.UTF_8));
            Path file = dir.resolve(path);
            if (Files.isRegularFile(file)) {
                digest.update((byte) 1);
                digest.update(Files.readAllBytes(file));
            } else {
                digest.update((byte) 0);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void writeIfChanged(Path file, byte[] content) throws IOException {
        if (Files.isRegularFile(file) && Arrays.equals(Files.readAllBytes(file), content)) {
            return;
        }
        AtomicFiles.write(file, content);
    }
}
