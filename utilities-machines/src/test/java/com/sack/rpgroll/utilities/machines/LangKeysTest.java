package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.utilities.api.MachineSpec;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LangKeysTest {
    // Del disco y no del classpath: la base tiene archivos con el mismo nombre
    private static YamlConfiguration lang(String locale) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
    }

    @Test void namesExistInAllLocales() {
        for (String locale : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = lang(locale);
            for (MachineSpec m : MachineCatalog.all()) {
                String name = y.getString("device." + m.id() + ".name");
                assertNotNull(name, locale + " " + m.id());
                assertFalse(name.isBlank(), locale + " " + m.id());
            }
            assertEquals(lang("es").getKeys(true), y.getKeys(true), locale);
            assertEquals(Set.of("device"), y.getKeys(false)); // lo demás lo pone la base
        }
        assertEquals("Horno eléctrico", lang("es").getString("device.furnace_electric.name"));
        assertEquals("Trituradora", lang("es").getString("device.crusher.name"));
        assertEquals("Fundidora de aleaciones", lang("es").getString("device.alloy_smelter.name"));
        assertEquals("Compactadora", lang("es").getString("device.compactor.name"));
        assertEquals("Prensa industrial", lang("es").getString("device.press_industrial.name"));
    }
}
