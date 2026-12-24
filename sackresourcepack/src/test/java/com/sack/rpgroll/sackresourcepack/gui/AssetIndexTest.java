package com.sack.rpgroll.sackresourcepack.gui;

import com.sack.rpgroll.sackresourcepack.gui.AssetIndex.Entry;
import com.sack.rpgroll.sackresourcepack.gui.AssetIndex.Type;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetIndexTest {

    @TempDir
    Path dir;

    @Test
    void listsTheAssetsOfTheZipByPath() throws IOException {
        List<Entry> entries = AssetIndex.read(zip("pack.mcmeta", "assets/b/lang/es_es.json", "assets/A/sounds.json",
                "assets/a/models/item/x.json"));

        assertEquals(List.of(new Entry("a/models/item/x.json", Type.MODELS, 3), new Entry("A/sounds.json", Type.SOUNDS, 3),
                new Entry("b/lang/es_es.json", Type.LANG, 3)), entries);
    }

    /** Manda la carpeta que va tras el namespace: antes, una textura de armadura salía como modelo. */
    @Test
    void theTypeIsTheFolderAfterTheNamespace() throws IOException {
        assertEquals(List.of(Type.OTHER, Type.FONT, Type.ITEMS, Type.PARTICLES, Type.SOUNDS, Type.TEXTURES),
                AssetIndex.read(zip("assets/a/equipment/x.json", "assets/a/font/x.json", "assets/a/items/x.json",
                        "assets/a/particles/x.json", "assets/a/sounds/lang/x.ogg", "assets/a/textures/models/armor/x.png"))
                        .stream().map(Entry::type).toList());
    }

    @Test
    void onlyAnItemDefinitionHasAModelToShow() {
        assertEquals("rpgroll:armas/espada", new Entry("rpgroll/items/armas/espada.json", Type.ITEMS, 1).itemModel().toString());
        assertNull(new Entry("rpgroll/items/leeme.txt", Type.ITEMS, 1).itemModel());
        assertNull(new Entry("rpgroll/items/Espada Rara.json", Type.ITEMS, 1).itemModel());
        assertNull(new Entry("rpgroll/models/item/espada.json", Type.MODELS, 1).itemModel());
    }

    @Test
    void withoutAZipThereIsNothingToList() {
        assertEquals(List.of(), AssetIndex.read(dir.resolve("nada.zip").toFile()));
    }

    @Test
    void everyTypeHasItsNameInTheThreeLanguages() {
        for (String locale : List.of("es", "en", "pt_BR")) {
            YamlConfiguration lang = YamlConfiguration
                    .loadConfiguration(Path.of("src/main/resources/lang/" + locale + ".yml").toFile());
            for (Type type : Type.values()) {
                assertTrue(lang.isString("gui.asset-browser.type-" + type.name().toLowerCase(Locale.ROOT)), locale + " " + type);
            }
        }
    }

    private java.io.File zip(String... names) throws IOException {
        Path zip = dir.resolve("pack.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String name : names) {
                out.putNextEntry(new ZipEntry(name));
                out.write(new byte[] { 1, 2, 3 });
            }
        }
        return zip.toFile();
    }
}
