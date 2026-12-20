package com.sack.rpgroll.traders.reputation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.ascension.deferred.FactionManager;
import com.sack.rpgroll.ascension.engine.FactionEngine;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

class AscensionLinkTest {

    static final UUID ANA = new UUID(0, 1);

    final FactionEngine engine = mock(FactionEngine.class);
    final FactionManager factions = mock(FactionManager.class);
    final Player ana = mock(Player.class);
    final AscensionLink link = new AscensionLink(engine, factions, Map.of(ANA, ana)::get);

    @Test
    void passesPointsToTheOnlinePlayer() {
        link.add(ANA, "kingdom", 3);
        verify(engine).addReputation(ana, "kingdom", 3);
    }

    @Test
    void offlineOrNothingDoesNotCall() {
        link.add(new UUID(0, 2), "kingdom", 3);
        link.add(ANA, "kingdom", 0);
        verify(engine, never()).addReputation(any(), any(), anyInt());
    }

    @Test
    void existsAsksAscension() {
        when(factions.exists("kingdom")).thenReturn(true);
        assertTrue(link.exists("kingdom"));
        assertFalse(link.exists("reino"));
    }

    /** Sin Ascension ni Quests instalados, cargar cualquier otra clase que los nombre rompería el arranque. */
    @Test
    void onlyTheBridgesNameTheOtherPlugins() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            assertEquals(List.of("AscensionLink.java", "QuestReputationListener.java"),
                    files.filter(f -> f.toString().endsWith(".java")).filter(f -> {
                        String code = read(f);
                        return code.contains("com.sack.rpgroll.ascension.") || code.contains("com.sack.rpgroll.quests.");
                    }).map(f -> f.getFileName().toString()).sorted().toList());
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
