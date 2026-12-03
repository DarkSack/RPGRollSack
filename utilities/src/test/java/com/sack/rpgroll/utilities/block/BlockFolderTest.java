package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class BlockFolderTest {
    @TempDir Path dir;
    @TempDir Path jars;

    private File folder() {
        return dir.resolve("blocks").toFile();
    }

    private JarResources jar(Map<String, String> files) throws IOException {
        return new JarResources(JarResourcesTest.jar(jars, files));
    }

    private Set<String> copied() throws IOException {
        return Files.readAllLines(folder().toPath().resolve(".copied"), StandardCharsets.UTF_8).stream()
                .filter(l -> !l.isBlank() && !l.startsWith("#")).collect(Collectors.toSet());
    }

    private void write(String path, String text) throws IOException {
        Path p = folder().toPath().resolve(path);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text, StandardCharsets.UTF_8);
    }

    @Test void firstStartCopiesEverything() throws IOException {
        List<String> done = BlockFolder.syncDefaults(folder(), jar(Map.of("blocks/crusher.yml", "c", "blocks/sub/press.yml", "p")));
        assertEquals(Set.of("crusher", "press"), Set.copyOf(done));
        assertEquals("c", Files.readString(folder().toPath().resolve("crusher.yml")));
        assertEquals("p", Files.readString(folder().toPath().resolve("sub/press.yml")));
        assertEquals(Set.of("crusher", "press"), copied());
        assertTrue(Files.readString(folder().toPath().resolve(".copied")).startsWith("#"));
    }

    @Test void deletedBlockDoesNotComeBack() throws IOException {
        JarResources j = jar(Map.of("blocks/crusher.yml", "c", "blocks/press.yml", "p"));
        BlockFolder.syncDefaults(folder(), j);
        Files.delete(folder().toPath().resolve("crusher.yml"));
        assertEquals(List.of(), BlockFolder.syncDefaults(folder(), j));
        assertFalse(Files.exists(folder().toPath().resolve("crusher.yml")));
        assertEquals(Set.of("crusher", "press"), copied());
    }

    @Test void deletingCopiedRestoresAll() throws IOException {
        JarResources j = jar(Map.of("blocks/crusher.yml", "c", "blocks/press.yml", "p"));
        BlockFolder.syncDefaults(folder(), j);
        Files.delete(folder().toPath().resolve("crusher.yml"));
        Files.delete(folder().toPath().resolve("press.yml"));
        Files.delete(folder().toPath().resolve(".copied"));
        assertEquals(Set.of("crusher", "press"), Set.copyOf(BlockFolder.syncDefaults(folder(), j)));
    }

    @Test void newDefaultInAnUpdateIsCopied() throws IOException {
        BlockFolder.syncDefaults(folder(), jar(Map.of("blocks/crusher.yml", "c")));
        assertEquals(List.of("washer"), BlockFolder.syncDefaults(folder(),
                jar(Map.of("blocks/crusher.yml", "c", "blocks/washer.yml", "w"))));
        assertEquals(Set.of("crusher", "washer"), copied());
    }

    @Test void editedFileIsNeverOverwritten() throws IOException {
        write("crusher.yml", "mio");
        assertEquals(List.of(), BlockFolder.syncDefaults(folder(), jar(Map.of("blocks/crusher.yml", "c"))));
        assertEquals("mio", Files.readString(folder().toPath().resolve("crusher.yml")));
        assertEquals(Set.of("crusher"), copied()); // ya existía: cuenta como entregado
        // En otra subcarpeta también cuenta como existente
        write("mias/press.yml", "mio");
        assertEquals(List.of(), BlockFolder.syncDefaults(folder(), jar(Map.of("blocks/press.yml", "p"))));
        assertFalse(Files.exists(folder().toPath().resolve("press.yml")));
    }

    @Test void sameIdInTwoFoldersIsDuplicate() throws IOException {
        write("b/crusher.yml", "x");
        write("a/crusher.yml", "x");
        BlockFolder.Scan s = BlockFolder.scan(folder());
        assertEquals(1, s.files().size());
        assertEquals("a/crusher.yml", s.files().getFirst().path());
        assertEquals("crusher", s.files().getFirst().id());
        assertEquals(List.of(new Problem("b/crusher.yml", "crusher", "duplicate")), s.problems());
    }

    @Test void badFileNameIsReported() throws IOException {
        write("Crusher.yml", "x");
        write(".hidden.yml", "x");
        write("ok.yml", "x");
        write("notes.txt", "x");
        BlockFolder.Scan s = BlockFolder.scan(folder());
        assertEquals(List.of("ok"), s.files().stream().map(BlockFolder.Found::id).toList());
        assertEquals(List.of(new Problem("Crusher.yml", "Crusher", "id")), s.problems());
    }

    @Test void missingFolderIsEmpty() {
        BlockFolder.Scan s = BlockFolder.scan(folder());
        assertEquals(List.of(), s.files());
        assertEquals(List.of(), s.problems());
    }
}
