package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateStoreTest {

    @TempDir
    Path dir;

    private int reads;

    private BlockSource read(java.io.File file) throws IOException {
        reads++;
        if (Files.readString(file.toPath()).equals("roto")) {
            throw new IOException("no es un .nbt");
        }
        return new BlockSource() {
            public int width() { return 4; }
            public int height() { return 5; }
            public int length() { return 6; }
            public List<SourceBlock> blocks() { return List.of(); }
        };
    }

    @Test
    void readsOnceAndKeepsIt() throws Exception {
        Files.writeString(dir.resolve("ash.nbt"), "x");
        TemplateStore store = new TemplateStore(dir, this::read);

        BlockSource first = store.get("ash.nbt").orElseThrow();

        assertSame(first, store.get("ash.nbt").orElseThrow());
        assertArrayEquals(new int[] { 4, 5, 6 }, store.size("ash.nbt").orElseThrow());
        assertEquals(1, reads);
    }

    @Test
    void aChangedFileIsReadAgain() throws Exception {
        Path file = dir.resolve("ash.nbt");
        Files.writeString(file, "x");
        TemplateStore store = new TemplateStore(dir, this::read);
        store.get("ash.nbt");

        Files.setLastModifiedTime(file, FileTime.fromMillis(Files.getLastModifiedTime(file).toMillis() + 5000));
        store.get("ash.nbt");

        assertEquals(2, reads);
    }

    @Test
    void missingOrBrokenIsEmpty() throws Exception {
        Files.writeString(dir.resolve("roto.nbt"), "roto");
        TemplateStore store = new TemplateStore(dir, this::read);

        assertTrue(store.get("nada.nbt").isEmpty());
        assertTrue(store.size("roto.nbt").isEmpty());
    }

    @Test
    void aNameCannotLeaveTheFolder() throws Exception {
        Files.writeString(dir.getParent().resolve("fuera.nbt"), "x");
        TemplateStore store = new TemplateStore(dir, this::read);

        assertTrue(store.get("../fuera.nbt").isEmpty());
        assertEquals(0, reads);
    }
}
