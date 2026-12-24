package com.sack.rpgroll.sackresourcepack.build;

import com.sack.rpgroll.sackresourcepack.event.PackBuildEvent;
import com.sack.rpgroll.sackresourcepack.event.PackGeneratedEvent;
import com.sack.rpgroll.sackresourcepack.manifest.AssetModule;
import com.sack.rpgroll.sackresourcepack.manifest.DependencyResolver;
import com.sack.rpgroll.sackresourcepack.manifest.ManifestScanner;
import com.sack.rpgroll.sackresourcepack.manifest.ResolutionResult;
import com.sack.rpgroll.sackresourcepack.merge.MergeEngine;
import com.sack.rpgroll.sackresourcepack.merge.MergeResult;
import com.sack.rpgroll.sackresourcepack.merge.PackMcMetaGenerator;
import com.sack.rpgroll.sackresourcepack.validation.ValidationEngine;
import com.sack.rpgroll.sackresourcepack.validation.ValidationIssue;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Construye el resource pack: escanea los módulos de assets, resuelve sus
 * dependencias, los fusiona en {@code build/merged/}, genera
 * {@code pack.mcmeta}, valida el resultado y lo empaqueta en
 * {@code build/resourcepack.zip}.
 * <p>
 * <b>Caché.</b> Construir con veinte módulos no es gratis, y la mayoría de
 * los arranques no cambian nada. Se guarda en {@code build/state.yml} una
 * firma de los módulos —id, versión, prioridad, dependencias y cada archivo
 * con su tamaño y fecha— y, si al volver a construir la firma coincide y el
 * ZIP sigue ahí, se devuelve el anterior sin tocar disco.
 * <p>
 * <b>Eventos.</b> Antes de construir se lanza {@link PackBuildEvent}, que otro
 * plugin puede cancelar; al terminar, {@link PackGeneratedEvent} con el ZIP y
 * su SHA-1, que es lo que necesita quien lo distribuye a los jugadores.
 * <p>
 * Reconstruido el 2026-09-12 a partir del bytecode del jar publicado: el
 * paquete {@code build} nunca llegó al repositorio porque el {@code .gitignore}
 * ignoraba cualquier carpeta llamada así. La lógica es la misma, línea por
 * línea; los comentarios originales se perdieron.
 */
public class BuildEngine {

    private static final LocalDateTime ZIP_DATE = LocalDateTime.of(1980, 1, 1, 0, 0);

    private final Plugin plugin;
    private final File contentDirectory;
    private final File buildDirectory;
    private final File mergedDirectory;
    private final File zipFile;
    private final File stateFile;
    private final int packFormat;

    private final ManifestScanner scanner;
    private final DependencyResolver resolver = new DependencyResolver();
    private final MergeEngine mergeEngine;
    private final PackMcMetaGenerator mcMetaGenerator = new PackMcMetaGenerator();
    private final ValidationEngine validationEngine = new ValidationEngine();

    private volatile BuildResult lastResult;
    private volatile MergeResult lastMergeResult;

    /** Lo que deja listo el hilo principal; {@code done} trae el resultado si no hace falta empaquetar. */
    private record Prepared(BuildResult done, List<AssetModule> modules, ResolutionResult resolution,
            String signature) {
    }

    public BuildEngine(Plugin plugin, File contentDirectory, int packFormat) {
        this.plugin = plugin;
        this.contentDirectory = contentDirectory;
        this.buildDirectory = new File(plugin.getDataFolder(), "build");
        this.mergedDirectory = new File(buildDirectory, "merged");
        this.zipFile = new File(buildDirectory, "resourcepack.zip");
        this.stateFile = new File(buildDirectory, "state.yml");
        this.packFormat = packFormat;
        this.scanner = new ManifestScanner(plugin, contentDirectory);
        this.mergeEngine = new MergeEngine(plugin);

        buildDirectory.mkdirs();
    }

    public File getZipFile() {
        return zipFile;
    }

    public BuildResult getLastResult() {
        return lastResult;
    }

    public MergeResult getLastMergeResult() {
        return lastMergeResult;
    }

    /** Módulo o módulos de los que sale {@code path} (dentro de assets/), también si el último build vino de la caché. */
    public String owner(String path) {

        MergeResult merged = lastMergeResult;
        BuildResult result = lastResult;

        if (merged != null || result == null) {
            return merged == null ? "?" : merged.fileOwners().getOrDefault(path, "?");
        }

        List<String> owners = result.modules().stream()
                .filter(module -> !module.excludes(path) && new File(module.assetsDirectory(), path).isFile())
                .map(AssetModule::id).toList();

        if (owners.isEmpty()) {
            return "?";
        }
        return MergeEngine.isJsonMergeTarget(path) ? String.join("+", owners) : owners.getLast();
    }

    public File getMergedDirectory() {
        return mergedDirectory;
    }

    /**
     * @param force true para reconstruir aunque la caché diga que no cambió nada
     */
    public BuildResult build(boolean force) {
        return announce(buildResult(force));
    }

    /**
     * Lo mismo que {@link #build}, entero fuera del hilo del servidor: con un pack grande,
     * /srp rebuild lo dejaba congelado más de diez segundos, y aun con el ZIP aparte, recorrer
     * los ~46.000 archivos para la firma costaba un tick de 0,7 s (medido el 2026-10-19).
     * {@link PackBuildEvent} sale asíncrono; {@code whenDone} y {@link PackGeneratedEvent},
     * en el hilo principal.
     */
    public void buildAsync(boolean force, Consumer<BuildResult> whenDone) {

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            BuildResult result = buildResult(force);
            Bukkit.getScheduler().runTask(plugin, () -> whenDone.accept(announce(result)));
        });
    }

    private synchronized BuildResult buildResult(boolean force) {
        Prepared prepared = prepare(force);
        return prepared.done() != null ? prepared.done() : pack(prepared);
    }

    private Prepared prepare(boolean force) {

        List<AssetModule> rawModules = scanner.scan();
        ResolutionResult resolution = resolver.resolve(rawModules);
        List<AssetModule> modules = resolution.orderedModules();

        String signature = computeSignature(modules);

        if (!force && resolution.errors().isEmpty()) {

            BuildState cached = loadState();

            if (cached != null && cached.signature().equals(signature) && hasCachedZip(cached)) {
                lastResult = new BuildResult(zipFile, cached.sha1(), List.of(), true, modules, List.of());
                return new Prepared(lastResult, modules, resolution, signature);
            }
        }

        PackBuildEvent buildEvent = new PackBuildEvent(!Bukkit.isPrimaryThread());
        Bukkit.getPluginManager().callEvent(buildEvent);

        if (buildEvent.isCancelled()) {
            lastResult = new BuildResult(zipFile, "",
                    List.of(ValidationIssue.error("Build cancelado por otro plugin (PackBuildEvent).")),
                    false, modules, resolution.errors());
            return new Prepared(lastResult, modules, resolution, signature);
        }

        return new Prepared(null, modules, resolution, signature);
    }

    private BuildResult pack(Prepared prepared) {

        List<AssetModule> modules = prepared.modules();
        ResolutionResult resolution = prepared.resolution();

        List<ValidationIssue> issues = new ArrayList<>();
        String sha1 = "";

        try {
            MergeResult mergeResult = mergeEngine.merge(modules, mergedDirectory);
            lastMergeResult = mergeResult;
            mcMetaGenerator.generate(mergedDirectory, packFormat, modules);
            issues.addAll(validationEngine.validate(mergeResult, modules));

            if (resolution.errors().isEmpty()
                    && issues.stream().noneMatch(issue -> issue.severity() == ValidationIssue.Severity.ERROR)) {
                sha1 = zipDirectory(mergedDirectory, zipFile);
                saveState(new BuildState(prepared.signature(), sha1, System.currentTimeMillis()));
            }
        } catch (IOException | UncheckedIOException e) {
            issues.add(ValidationIssue.error("No se pudo generar el ZIP: " + e.getMessage()));
        }

        lastResult = new BuildResult(zipFile, sha1, issues, false, modules, resolution.errors());
        return lastResult;
    }

    /** El evento de "pack generado", siempre en el hilo principal. Un ZIP fallido (sin SHA1) no se anuncia. */
    private BuildResult announce(BuildResult result) {

        if (result.isPublishable() && !result.fromCache()) {
            Bukkit.getPluginManager().callEvent(new PackGeneratedEvent(zipFile, result.sha1(), false));
        }

        return result;
    }

    /**
     * Huella de lo que entraría en el pack: metadatos de cada módulo y cada
     * archivo de assets con su tamaño y fecha de modificación. No lee el
     * contenido de los archivos — con tamaño y fecha basta para saber si algo
     * cambió, y leerlos todos en cada arranque anularía el sentido de la caché.
     */
    private String computeSignature(List<AssetModule> modules) {

        // Las versiones anteriores podían cachear un ZIP con errores.
        StringBuilder builder = new StringBuilder("validated-v2|");

        for (AssetModule module : modules) {

            builder.append(module.id()).append('|')
                    .append(module.version()).append('|')
                    .append(module.priority()).append('|')
                    .append(module.depends()).append('|')
                    .append(module.optional()).append(';');

            File assetsDir = module.assetsDirectory();

            if (!assetsDir.isDirectory()) {
                continue;
            }

            try (Stream<Path> walk = Files.walk(assetsDir.toPath())) {
                walk.filter(Files::isRegularFile)
                        .sorted()
                        .forEach(path -> {
                            File file = path.toFile();
                            builder.append(path).append(':')
                                    .append(file.length()).append(':')
                                    .append(file.lastModified()).append(';');
                        });
            } catch (IOException ignored) {
                // Un módulo ilegible cambia la firma igual (le faltan archivos),
                // así que el próximo build no saldrá de una caché equivocada.
            }
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(builder.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hashed);
        } catch (Exception e) {
            return builder.toString();
        }
    }

    /** Empaqueta la carpeta en un ZIP y devuelve su SHA-1 en hexadecimal. */
    private String zipDirectory(File sourceDirectory, File targetZip) throws IOException {

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
            try (Stream<Path> walk = Files.walk(sourceDirectory.toPath())) {
                for (Path path : walk.filter(Files::isRegularFile).sorted().toList()) {
                    // Barras normales siempre: el cliente de Minecraft no
                    // entiende las de Windows dentro de un ZIP.
                    String relative = sourceDirectory.toPath().relativize(path).toString().replace('\\', '/');
                    ZipEntry entry = new ZipEntry(relative);
                    // Fecha fija: el mismo contenido da el mismo SHA-1, y nadie vuelve a descargar un pack igual.
                    entry.setTimeLocal(ZIP_DATE);
                    zip.putNextEntry(entry);
                    Files.copy(path, zip);
                    zip.closeEntry();
                }
            }
        }

        byte[] zipBytes = buffer.toByteArray();
        String hash = HexFormat.of().formatHex(sha1Digest().digest(zipBytes));
        // Files.createTempFile lo haría legible solo para su dueño, y un servidor web aparte respondería 403.
        Path temporal = File.createTempFile("resourcepack-", ".tmp", buildDirectory).toPath();

        try {
            Files.write(temporal, zipBytes);
            Files.move(temporal, targetZip.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return hash;
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private boolean hasCachedZip(BuildState cached) {
        try (var input = new DigestInputStream(Files.newInputStream(zipFile.toPath()), sha1Digest())) {
            input.transferTo(OutputStream.nullOutputStream());
            return cached.sha1().equals(HexFormat.of().formatHex(input.getMessageDigest().digest()));
        } catch (IOException e) {
            return false;
        }
    }

    private static MessageDigest sha1Digest() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private BuildState loadState() {

        if (!stateFile.isFile()) {
            return null;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(stateFile);
        String signature = config.getString("signature");
        String sha1 = config.getString("sha1");

        if (signature == null || sha1 == null) {
            return null;
        }

        return new BuildState(signature, sha1, config.getLong("built-at", 0L));
    }

    private void saveState(BuildState state) {

        YamlConfiguration config = new YamlConfiguration();
        config.set("signature", state.signature());
        config.set("sha1", state.sha1());
        config.set("built-at", state.builtAtMillis());

        try {
            config.save(stateFile);
        } catch (IOException e) {
            plugin.getLogger().warning("✘ Error guardando build/state.yml: " + e.getMessage());
        }
    }

    /** Borra la caché: el próximo {@link #build(boolean)} reconstruye sí o sí. */
    public void invalidateCache() {
        if (stateFile.isFile()) {
            stateFile.delete();
        }
    }

}
