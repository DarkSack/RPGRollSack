package com.sack.rpgroll.utilities.machines;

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

    /** Los nombres viven en el name de cada archivo de blocks/; el lang de Machines ya no trae ninguno. */
    @Test void namesExistInAllLocales() {
        for (String locale : List.of("es", "en", "pt_BR")) {
            for (String id : Blocks.IDS) {
                String name = Blocks.def(id).names().get(locale);
                assertNotNull(name, locale + " " + id);
                assertFalse(name.isBlank(), locale + " " + id);
            }
            YamlConfiguration y = lang(locale);
            assertEquals(Set.of("device"), y.getKeys(false), locale); // lo demás lo pone la base
            assertEquals(Set.of(), y.getConfigurationSection("device").getKeys(false), locale);
        }
        assertEquals(List.of("Horno eléctrico", "Trituradora", "Fundidora de aleaciones", "Compactadora", "Prensa industrial",
                        "Lavadora de minerales", "Purificadora", "Destilador", "Extrusora", "Licuadora", "Solidificadora", "Refinadora", "Cristalizadora",
                        "Pulverizadora", "Descompactadora", "Cortadora", "Separadora", "Centrifugadora", "Enriquecedora", "Ensambladora",
                        "Recicladora", "Fabricadora molecular", "Fabricador automático", "Encantador automático", "Desencantador",
                        "Reparadora", "Cervecería automática", "Clasificador", "Generador de bloques",
                        "Minero mecánico", "Colocador de bloques", "Usuario mecánico", "Pescador automático", "Recolector de objetos",
                        "Recolector de experiencia", "Alimentador automático", "Detector industrial",
                        "Horno industrial", "Refinería", "Procesador de minerales", "Ensambladora industrial", "Carcasa industrial", "Carcasa cuántica"),
                Blocks.IDS.stream().map(id -> Blocks.def(id).names().get("es")).toList());
    }
}
