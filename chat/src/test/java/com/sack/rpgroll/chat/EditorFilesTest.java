package com.sack.rpgroll.chat;

import com.sack.rpgroll.chat.channel.ChannelDefinitionWriter;
import com.sack.rpgroll.chat.channel.ChannelParser;
import com.sack.rpgroll.chat.emote.EmoteDefinitionWriter;
import com.sack.rpgroll.chat.emote.EmoteParser;
import com.sack.rpgroll.chat.language.LanguageDefinitionWriter;
import com.sack.rpgroll.chat.language.LanguageParser;
import com.sack.rpgroll.chat.role.ChatRole;
import com.sack.rpgroll.chat.role.ChatRoleDefinitionWriter;
import com.sack.rpgroll.chat.role.ChatRoleParser;
import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Guardar desde los editores no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final Logger LOG = Logger.getLogger("test");

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("channels", new ChannelParser(), d -> new ChannelDefinitionWriter(d, LOG)::save),
                saving("roles", new ChatRoleParser(), d -> new ChatRoleDefinitionWriter(d, LOG)::save),
                saving("emotes", new EmoteParser(), d -> new EmoteDefinitionWriter(d, LOG)::save),
                saving("languages", new LanguageParser(), d -> new LanguageDefinitionWriter(d, LOG)::save));
    }

    private <T extends RPGContent> DynamicTest saving(String name, ContentParser<T> parser,
            Function<File, Consumer<T>> writer) {
        return DynamicTest.dynamicTest(name, () -> {
            Path folder = Files.createDirectory(data.resolve(name));
            List<Path> shipped;
            try (Stream<Path> files = Files.list(SHIPPED.resolve(name))) {
                shipped = files.filter(file -> !file.getFileName().toString().startsWith("_")).sorted().toList();
            }
            assertFalse(shipped.isEmpty());
            for (Path file : shipped) {
                YamlConfiguration translated = read(file);
                translated.set("translations.fr.nota", "en français");
                translated.save(folder.resolve(file.getFileName()).toFile());
            }
            for (Path file : shipped) {
                T content = parser.parse(read(file));
                writer.apply(folder.toFile()).accept(content);
                YamlConfiguration after = read(folder.resolve(file.getFileName()));
                assertEquals(content, parser.parse(after), file.toString());
                assertEquals("en français", after.getString("translations.fr.nota"), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    /** Un cambio se guarda en el archivo del que salió, «premium.yml», no en «vip.yml». */
    @Test
    void aFileWithAnotherNameIsNotDuplicated() throws Exception {
        Path folder = Files.createDirectory(data.resolve("roles"));
        Files.copy(SHIPPED.resolve("roles/vip.yml"), folder.resolve("premium.yml"));

        new ChatRoleDefinitionWriter(folder.toFile(), LOG)
                .save(new ChatRole("vip", "&b[VIP] ", "", "AQUA", "DIAMOND", 5, ""));

        assertArrayEquals(new String[] { "premium.yml" }, folder.toFile().list());
        assertEquals("&b[VIP] ", read(folder.resolve("premium.yml")).getString("prefix"));
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo. */
    @Test
    void theExampleFileIsNotOverwritten() throws IOException {
        Path folder = Files.createDirectory(data.resolve("roles"));
        Files.writeString(folder.resolve("_ejemplo.yml"), "id: vip\nprefix: Ejemplo\n");

        new ChatRoleDefinitionWriter(folder.toFile(), LOG).save(new ChatRole("vip", "Nuevo", "", "AQUA", "", 0, ""));

        assertEquals("Ejemplo", read(folder.resolve("_ejemplo.yml")).getString("prefix"));
        assertEquals("Nuevo", read(folder.resolve("vip.yml")).getString("prefix"));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
