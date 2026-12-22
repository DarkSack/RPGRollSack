package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class KitchenHolderTest {

    private final KitchenHolder holder = new KitchenHolder();

    private int load(Path folder) {
        return holder.load(ContentRegistry.load(folder, ref -> true),
                content -> new Kitchen(content, null, null, null, null, Map.of())).size();
    }

    @Test
    void brokenFileKeepsThePreviousContent(@TempDir Path folder) throws Exception {
        Path file = Files.createDirectories(folder.resolve("ingredients")).resolve("a.yml");
        Files.writeString(file, "salt: {recipe: {station: evaporator, water: 3, duration_ticks: 20}}\n");
        load(folder);
        Kitchen before = holder.get();
        assertEquals(1, before.content().recipes().size());

        Files.writeString(file, "salt: {recipe: [\n");
        assertEquals(1, load(folder));
        assertSame(before, holder.get());

        // Una entrada mala no es un archivo roto: lo demás se recarga.
        Files.writeString(file, "pepper: {recipe: {station: evaporator, water: 3, duration_ticks: 20}}\nSAL: {}\n");
        load(folder);
        assertEquals("pepper", holder.get().content().recipes().iterator().next().id());
    }
}
