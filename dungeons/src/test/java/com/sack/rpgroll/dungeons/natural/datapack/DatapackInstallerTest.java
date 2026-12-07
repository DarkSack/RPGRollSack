package com.sack.rpgroll.dungeons.natural.datapack;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.Naturals;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackInstaller.Entry;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackInstaller.Result;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatapackInstallerTest {

    private static final byte[] NBT = { 1, 2, 3 };
    private static final String ID = "forgotten_crypt";
    private static final String STRUCTURE = "data/rpgroll_dungeons/worldgen/structure/forgotten_crypt.json";
    private static final String SET = "data/rpgroll_dungeons/worldgen/structure_set/forgotten_crypt.json";
    private static final String NBT_PATH = "data/rpgroll_dungeons/structure/forgotten_crypt.nbt";
    private static final String EMPTY_TAG = new String(DatapackContent.biomeTag(List.of()), StandardCharsets.UTF_8);

    @TempDir
    Path dir;

    private DatapackInstaller installer() {
        return new DatapackInstaller(dir, Logger.getLogger("test"));
    }

    private static Entry writable(NaturalDefinition n) {
        return new Entry(n, true, true, NBT);
    }

    private String read(String path) throws IOException {
        return Files.readString(dir.resolve(path));
    }

    private String tag() throws IOException {
        return read(DatapackContent.biomeTagPath(ID));
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(Files::isRegularFile).toList();
        }
    }

    @Test
    void firstInstallWritesEverythingAndIsPending() throws IOException {
        DatapackInstaller installer = installer();

        Result r = installer.install(List.of(writable(Naturals.crypt())));

        assertTrue(r.firstInstall());
        assertTrue(r.changed());
        assertEquals(Set.of(ID), r.written());
        assertEquals(Set.of(), r.retired());
        for (String path : DatapackContent.filesFor(Naturals.crypt(), true, NBT).keySet()) {
            assertTrue(Files.isRegularFile(dir.resolve(path)), path);
        }
        assertEquals(DatapackContent.PACK_MCMETA, read("pack.mcmeta"));
        assertTrue(Files.isRegularFile(dir.resolve("manifest.yml")));
        assertTrue(installer.pendingRestart(ID));
    }

    @Test
    void sameContentChangesNothing() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));
        FileTime old = FileTime.fromMillis(1_000_000_000_000L);
        for (Path p : files()) {
            Files.setLastModifiedTime(p, old);
        }

        DatapackInstaller next = installer();
        Result r = next.install(List.of(writable(Naturals.crypt())));

        assertFalse(r.changed());
        assertFalse(r.firstInstall());
        assertFalse(next.pendingRestart(ID));
        for (Path p : files()) {
            assertEquals(old, Files.getLastModifiedTime(p), p.toString());
        }
    }

    @Test
    void changedSpacingRewritesAndIsPending() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));

        DatapackInstaller next = installer();
        Result r = next.install(List.of(writable(Naturals.withSpacing(Naturals.crypt(), 50, 20))));

        assertTrue(r.changed());
        assertTrue(read(SET).contains("\"spacing\": 50"));
        assertTrue(next.pendingRestart(ID));
    }

    @Test
    void pendingSurvivesSecondInstallInSameBoot() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));
        DatapackInstaller next = installer();
        List<Entry> changed = List.of(writable(Naturals.withSpacing(Naturals.crypt(), 50, 20)));

        next.install(changed);
        Result again = next.install(changed);

        assertTrue(again.changed());
        assertTrue(next.pendingRestart(ID));
    }

    @Test
    void removedNaturalIsRetired() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));
        String structure = read(STRUCTURE);

        DatapackInstaller next = installer();
        Result r = next.install(List.of());

        assertEquals(Set.of(ID), r.retired());
        assertTrue(r.changed());
        assertEquals(structure, read(STRUCTURE));
        assertEquals(EMPTY_TAG, tag());
        assertTrue(next.pendingRestart(ID));
    }

    @Test
    void notWritableNewNaturalIsSkipped() throws IOException {
        DatapackInstaller installer = installer();

        Result r = installer.install(List.of(new Entry(Naturals.crypt(), true, false, null)));

        assertEquals(Set.of(), r.written());
        assertTrue(files().stream().noneMatch(p -> p.getFileName().toString().startsWith(ID)));
        assertFalse(installer.pendingRestart(ID));
    }

    @Test
    void notWritableKnownNaturalKeepsOldFiles() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));
        String set = read(SET);

        installer().install(List.of(new Entry(Naturals.withSpacing(Naturals.crypt(), 50, 20), true, false, null)));

        assertArrayEquals(NBT, Files.readAllBytes(dir.resolve(NBT_PATH)));
        assertEquals(set, read(SET));
        assertEquals(EMPTY_TAG, tag());
    }

    @Test
    void inactiveNaturalGetsEmptyTag() throws IOException {
        installer().install(List.of(new Entry(Naturals.crypt(), false, true, NBT)));

        assertEquals(EMPTY_TAG, tag());
    }

    @Test
    void unsafeIdIsNeverWritten() throws IOException {
        DatapackInstaller installer = installer();

        Result r = installer.install(List.of(writable(Naturals.withId(Naturals.crypt(), "Cripta Olvidada"))));

        assertEquals(Set.of(), r.written());
        assertTrue(files().stream().noneMatch(p -> p.toString().contains("Cripta")));
    }

    @Test
    void foreignFilesAreLeftAlone() throws IOException {
        Path foreign = dir.resolve("data/otro/cosa.json");
        Files.createDirectories(foreign.getParent());
        Files.writeString(foreign, "{}");

        installer().install(List.of());

        assertEquals("{}", Files.readString(foreign));
    }

    @Test
    void noTempFilesLeft() throws IOException {
        installer().install(List.of(writable(Naturals.crypt())));
        installer().install(List.of());

        assertTrue(files().stream().noneMatch(p -> p.toString().endsWith(".tmp")));
    }
}
