package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class KitchenHolderTest {

    private final KitchenHolder holder = new KitchenHolder();

    private int load(Path folder) {
        return load(folder, true);
    }

    private int load(Path folder, boolean keep) {
        return holder.load(ContentRegistry.load(folder, ref -> true),
                content -> new Kitchen(content, null, null, null, null, null, Map.of()), keep).size();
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
        load(folder, false);
        assertNotSame(before, holder.get(), "la del arranque se leyó sin los ítems de los demás módulos");
        Files.writeString(file, "salt: {recipe: {station: evaporator, water: 3, duration_ticks: 20}}\n");
        load(folder);
        before = holder.get();

        // Tampoco se queda sin calor, sin combustible, sin nutrición ni sin efectos por un despiste.
        for (String table : new String[]{"stations/_heat.yml", "stations/_fuel.yml", "nutrition.yml", "effects.yml"}) {
            Files.createDirectories(folder.resolve("stations"));
            Files.writeString(folder.resolve(table), "high: [\n");
            assertEquals(2, load(folder), table); // y que nadie usa la sal
            assertSame(before, holder.get(), table);
            Files.delete(folder.resolve(table));
        }

        // Una entrada mala no es un archivo roto: lo demás se recarga.
        Files.writeString(file, "pepper: {recipe: {station: evaporator, water: 3, duration_ticks: 20}}\nSAL: {}\n");
        load(folder);
        assertEquals("pepper", holder.get().content().recipes().iterator().next().id());
    }
}
