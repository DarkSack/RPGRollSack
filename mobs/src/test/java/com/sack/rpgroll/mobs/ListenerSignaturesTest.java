package com.sack.rpgroll.mobs;

import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Si un método de un oyente (también el de una lambda) nombra una clase de un
 * plugin opcional, Paper no registra ninguno de sus eventos cuando ese plugin
 * falta. Esas clases van en {@code integration}.
 */
class ListenerSignaturesTest {

    private static final List<String> ALWAYS_THERE = List.of("java.", "org.bukkit.", "io.papermc.",
            "com.destroystokyo.", "net.kyori.", "com.sack.rpgroll.mobs.", "com.sack.rpgroll.common.",
            "com.sack.rpgroll.gui."); // las dos últimas, de la Lib, que es obligatoria

    @Test
    void listenersNameNoOptionalPlugin() throws Exception {

        List<String> problems = new ArrayList<>();
        int listeners = 0;

        for (String name : classNames()) {
            try {
                Class<?> type = Class.forName(name, false, getClass().getClassLoader());
                if (!Listener.class.isAssignableFrom(type)) {
                    continue;
                }
                listeners++;
                for (Method method : type.getDeclaredMethods()) {
                    Stream.concat(Stream.of(method.getReturnType()), Stream.of(method.getParameterTypes()))
                            .filter(used -> !used.isPrimitive() && !used.isArray()
                                    && ALWAYS_THERE.stream().noneMatch(used.getName()::startsWith))
                            .forEach(used -> problems.add(name + "." + method.getName() + " usa " + used.getName()));
                }
            } catch (NoClassDefFoundError e) {
                // Solo importa en los oyentes: un comando o una integración sí puede nombrar a su plugin.
                if (name.contains("listener") || name.endsWith("Hooks") || name.endsWith("Engine")) {
                    problems.add(name + " necesita " + e.getMessage());
                }
            }
        }

        assertTrue(listeners > 5, "oyentes encontrados: " + listeners);
        assertEquals(List.of(), problems);
    }

    private static List<String> classNames() throws IOException, URISyntaxException {

        Path root = Path.of(MobsPlugin.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (Stream<Path> files = Files.walk(root)) {
            return files.map(root::relativize).map(Path::toString).filter(file -> file.endsWith(".class"))
                    .map(file -> file.substring(0, file.length() - 6).replace('\\', '.').replace('/', '.')).toList();
        }
    }
}
