package com.sack.rpgroll.structures.editor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ExporterTest {

    @TempDir File dir;
    File structures, schematics, otherStructures, otherSchematics;
    static final byte[] SCHEM = {0x1f, (byte) 0x8b, 8, 0, 1, 2, 3, (byte) 0xff};
    static final String YML = "# hecha a mano\nname: {es: Choza}\ncategory: casas\ntier: 1\nschematic: rural/choza.nbt\n";

    @BeforeEach void setUp() throws IOException {
        structures = new File(dir, "a/structures");
        schematics = new File(dir, "a/schematics");
        otherStructures = new File(dir, "b/structures");
        otherSchematics = new File(dir, "b/schematics");
        for (File f : new File[] {structures, new File(schematics, "rural"), otherStructures, otherSchematics}) {
            f.mkdirs();
        }
        Files.writeString(new File(structures, "choza.yml").toPath(), YML);
        Files.write(new File(schematics, "rural/choza.nbt").toPath(), SCHEM);
    }

    @Test void exportThenImportGivesTheSameBytes() throws IOException {
        File zip = new File(dir, "exports/choza.zip");
        Exporter.export(structures, schematics, "choza", zip);
        assertEquals("choza", Exporter.importZip(zip, otherStructures, otherSchematics));
        assertArrayEquals(YML.getBytes(StandardCharsets.UTF_8),
                Files.readAllBytes(new File(otherStructures, "choza.yml").toPath()));
        assertArrayEquals(SCHEM, Files.readAllBytes(new File(otherSchematics, "rural/choza.nbt").toPath()));
    }

    @Test void importOfAnExistingIdWritesNothing() throws IOException {
        File zip = new File(dir, "choza.zip");
        Exporter.export(structures, schematics, "choza", zip);
        Files.writeString(new File(otherStructures, "choza.yml").toPath(), "mía");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> Exporter.importZip(zip, otherStructures, otherSchematics));
        assertTrue(e.getMessage().contains("choza"), e.getMessage());
        assertEquals("mía", Files.readString(new File(otherStructures, "choza.yml").toPath()));
        assertFalse(new File(otherSchematics, "rural").exists());
    }

    @Test void zipWithDotDotIsRejected() throws IOException {
        File zip = new File(dir, "malo.zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
            out.putNextEntry(new ZipEntry("structures/malo.yml"));
            out.write("schematic: malo.nbt\n".getBytes(StandardCharsets.UTF_8));
            out.putNextEntry(new ZipEntry("schematics/../../evil.nbt"));
            out.write(SCHEM);
        }
        assertThrows(IllegalArgumentException.class, () -> Exporter.importZip(zip, otherStructures, otherSchematics));
        assertFalse(new File(otherStructures, "malo.yml").exists());
        assertFalse(new File(dir, "evil.nbt").exists());
        assertFalse(new File(dir, "b/evil.nbt").exists());
    }
}
