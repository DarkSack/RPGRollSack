package com.sack.rpgroll.utilities.block;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StockFilesTest {
    private static final String V1 = "recipes:\n  rod: {tier: 1}\n  gear: {tier: 1}\n";
    private static final String V2 = "recipes:\n  rod: {tier: 2}\n  gear: {tier: 2}\n  coil: {tier: 1}\n";
    private static final String MINE = V1.replace("gear: {tier: 1}", "gear: {tier: 9}");
    private static final String MERGED = V2.replace("gear: {tier: 2}", "gear: {tier: 9}");

    @TempDir Path dir;
    @TempDir Path jars;
    private final List<String> log = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();

    @BeforeEach void captureLog() {
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord r) { log.add(r.getLevel() + " " + r.getMessage()); }
            @Override public void flush() {}
            @Override public void close() {}
        });
    }

    /** Un arranque del servidor con ese archivo en el jar. */
    private void start(String stock) throws IOException {
        log.clear();
        new StockFiles(dir, new JarResources(JarResourcesTest.jar(jars, Map.of("recipes.yml", stock))), "Prueba", logger).sync("recipes.yml");
    }

    private void write(String path, String text) throws IOException {
        Files.createDirectories(dir.resolve(path).getParent());
        Files.writeString(dir.resolve(path), text, StandardCharsets.UTF_8);
    }

    private String read(String path) throws IOException {
        return Files.readString(dir.resolve(path), StandardCharsets.UTF_8);
    }

    private List<Path> backups() throws IOException {
        if (!Files.exists(dir.resolve("backups"))) return List.of();
        try (Stream<Path> s = Files.walk(dir.resolve("backups"))) {
            return s.filter(Files::isRegularFile).toList();
        }
    }

    @Test void missingFileIsCopied() throws IOException {
        start(V1);
        assertEquals(V1, read("recipes.yml"));
        assertEquals(V1, read(".stock/recipes.yml"));
        assertEquals(List.of(), backups());
        assertEquals(List.of(), log);
    }

    @Test void sameStockTouchesNothing() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        FileTime old = FileTime.fromMillis(1_000_000_000_000L);
        Files.setLastModifiedTime(dir.resolve("recipes.yml"), old);
        start(V1);
        assertEquals(old, Files.getLastModifiedTime(dir.resolve("recipes.yml")));
        assertEquals(List.of(), backups());
        assertEquals(List.of(), log);
    }

    @Test void updateMergesAndBacksUp() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        start(V2);
        assertEquals(MERGED, read("recipes.yml"));
        assertEquals(V2, read(".stock/recipes.yml"));
        assertEquals(1, backups().size());
        assertEquals(MINE, Files.readString(backups().getFirst()));
        assertEquals("recipes.yml", backups().getFirst().getFileName().toString());
        assertTrue(backups().getFirst().getParent().getFileName().toString().startsWith("archivos-"));
    }

    @Test void logSaysWhatChanged() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        start(V2);
        assertEquals(2, log.size(), log.toString());
        assertTrue(log.get(0).startsWith("INFO Prueba/recipes.yml: puesto al día (nuevas: 1, actualizadas: 1, quitadas: 0)"), log.get(0));
        assertTrue(log.get(0).contains("backups/archivos-"), log.get(0));
        assertEquals("INFO Prueba/recipes.yml: se queda tu 'recipes.gear'; la de serie ahora es: gear: {tier: 2}", log.get(1));
    }

    @Test void newCommentsOfAnUntouchedFileAreSaid() throws IOException {
        start(V1);
        start("# Cabecera\n" + V1);
        assertEquals("# Cabecera\n" + V1, read("recipes.yml"));
        assertTrue(log.getFirst().contains("puesto al día (solo los comentarios)"), log.toString());
    }

    @Test void conflictIsReportedOnce() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        start(V2);
        start(V2);
        assertEquals(List.of(), log);
        assertEquals(MERGED, read("recipes.yml"));
        assertEquals(1, backups().size());
    }

    @Test void brokenFileIsLeftAloneAndRetried() throws IOException {
        start(V1);
        write("recipes.yml", "recipes:\n  gear: {tier: 9\n");
        start(V2);
        assertEquals("recipes:\n  gear: {tier: 9\n", read("recipes.yml"));
        assertEquals(V1, read(".stock/recipes.yml"));
        assertEquals(1, log.size());
        assertTrue(log.getFirst().startsWith("WARNING Prueba/recipes.yml"), log.getFirst());
        write("recipes.yml", MINE);
        start(V2);
        assertEquals(MERGED, read("recipes.yml"));
    }

    @Test void cutBetweenFileAndStock() throws IOException {
        start(V1);
        write("recipes.yml", MERGED.replace("tier: 9", "tier: 2")); // se escribió, y la copia de serie no
        start(V2);
        assertEquals(V2, read("recipes.yml"));
        assertEquals(V2, read(".stock/recipes.yml"));
        assertEquals(List.of(), backups());
        assertEquals(List.of(), log);
    }

    @Test void olderJarGoesBack() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        start(V2);
        start(V1);
        assertEquals(MINE, read("recipes.yml"));
    }

    @Test void noStockYetOnlyAdds() throws IOException {
        write("recipes.yml", MINE);
        start(V2);
        assertEquals(MINE + "  coil: {tier: 1}\n", read("recipes.yml"));
        assertEquals(V2, read(".stock/recipes.yml"));
    }

    @Test void theServersFileCanBeSomewhereElse() throws IOException {
        JarResources v1 = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/a.yml", "ticks: 1\n")));
        write("blocks/mio/a.yml", "ticks: 1\n");
        new StockFiles(dir, v1, "Prueba", logger).sync("blocks/a.yml", dir.resolve("blocks/mio/a.yml"));
        JarResources v2 = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/a.yml", "ticks: 2\n")));
        new StockFiles(dir, v2, "Prueba", logger).sync("blocks/a.yml", dir.resolve("blocks/mio/a.yml"));
        assertEquals("ticks: 2\n", read("blocks/mio/a.yml"));
        assertFalse(Files.exists(dir.resolve("blocks/a.yml")));
        assertEquals("ticks: 2\n", read(".stock/blocks/a.yml"));
    }

    @Test void aDamagedStockCountsAsNone() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        write(".stock/recipes.yml", "\0".repeat(60)); // lo que deja un corte de luz
        start(V2);
        assertEquals(MINE + "  coil: {tier: 1}\n", read("recipes.yml"));
        assertEquals(V2, read(".stock/recipes.yml"));
    }

    @Test void aDiskErrorDoesNotStopTheStart() throws IOException {
        Files.createDirectories(dir.resolve("recipes.yml")); // una carpeta donde va el archivo
        start(V1);
        assertTrue(log.getFirst().startsWith("WARNING Prueba/recipes.yml"), log.toString());
    }

    @Test void leavesNoTemporaryFiles() throws IOException {
        start(V1);
        write("recipes.yml", MINE);
        start(V2);
        try (Stream<Path> s = Files.walk(dir)) {
            assertEquals(3, s.filter(Files::isRegularFile).count()); // el archivo, su copia de serie y el respaldo
        }
    }
}
