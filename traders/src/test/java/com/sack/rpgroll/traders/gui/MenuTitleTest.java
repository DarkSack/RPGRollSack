package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;

/** El fondo del inventario es gris claro: el título va oscuro sea cual sea el color del nombre. */
class MenuTitleTest {

    @ParameterizedTest
    @CsvSource({"es,shop", "es,confirm", "en,shop", "en,confirm", "pt_BR,shop", "pt_BR,confirm"})
    void titleIsDarkWhateverTheColorOfTheName(String language, String menu) {
        String template = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + language + ".yml"))
                .getString(menu + ".title");
        for (String name : new String[] {"&7Herrera del yunque", "<gradient:red:blue>Herrera del yunque</gradient>"}) {
            Component title = ComponentUtils.parse(template.replace("{name}", MenuIcons.plainName(name)));
            assertEquals("Herrera del yunque", PlainTextComponentSerializer.plainText().serialize(title));
            assertEquals(NamedTextColor.DARK_GRAY, title.color());
        }
    }
}
