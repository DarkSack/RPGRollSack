package com.sack.rpgroll.utilities.lang;

import com.sack.rpgroll.utilities.api.DeviceState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** YAML 1.1 lee ON/OFF/yes/no sin comillas como booleanos: esas claves tienen que ir entre comillas. */
class LangKeysTest {
    private static YamlConfiguration load(String locale) throws Exception {
        try (var in = LangKeysTest.class.getResourceAsStream("/lang/" + locale + ".yml")) {
            assertNotNull(in, locale);
            // el mismo cargador que usa LangManager
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    @Test void everyDeviceStateResolvesInAllLocales() throws Exception {
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            for (DeviceState s : DeviceState.values()) {
                String v = y.getString("state." + s.name());
                assertNotNull(v, locale + " state." + s.name());
                assertFalse(v.isBlank(), locale + " state." + s.name());
            }
            for (String k : new String[] {"menu.confirm.yes", "menu.confirm.no", "rpgu.debug.on", "rpgu.debug.off"}) {
                assertNotNull(y.getString(k), locale + " " + k);
            }
        }
    }
}
