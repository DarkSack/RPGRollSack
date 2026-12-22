package com.sack.rpgroll.licensing;

import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;

import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LibVersionTest {

    private final Plugin module = mock(Plugin.class, Answers.RETURNS_DEEP_STUBS);
    private final Logger logger = mock(Logger.class);

    @ParameterizedTest
    @CsvSource({"1.1.14,false", "1.1.9,false", "1.0.20,false", "1.1,false",
            "1.1.15,true", "1.1.15-dev,true", "1.1.16,true", "1.2,true", "1.2.0,true", "2.0.0,true"})
    void comparesByNumberNotByText(String version, boolean ok) {
        Plugin lib = mock(Plugin.class, Answers.RETURNS_DEEP_STUBS);
        when(lib.getPluginMeta().getVersion()).thenReturn(version);
        assertEquals(ok, check(lib));
    }

    @Test
    void saysWhatIsMissing() {
        assertFalse(check(null));
        verify(logger).severe(contains("RPGRoll-Prueba necesita RPGRoll-Lib 1.1.15 o más; hay ninguna"));
    }

    private boolean check(Plugin lib) {
        when(module.getServer().getPluginManager().getPlugin("RPGRoll-Lib")).thenReturn(lib);
        when(module.getLogger()).thenReturn(logger);
        when(module.getName()).thenReturn("RPGRoll-Prueba");
        return LibVersion.atLeast(module, "1.1.15");
    }
}
