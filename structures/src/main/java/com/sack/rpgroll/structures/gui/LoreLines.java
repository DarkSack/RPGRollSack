package com.sack.rpgroll.structures.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parte las líneas de lore de más de {@link #MAX} caracteres visibles en líneas parejas, con el color que traían,
 * para que el tooltip no se estire a lo ancho de la pantalla.
 * shortcut: copia del LoreLines de Traps adaptada a Component; pasarlo a la Lib cuando salga su próxima versión.
 */
final class LoreLines {

    static final int MAX = 42;
    private static final int TARGET = 38;
    private static final Pattern CODE = Pattern.compile("&(#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR])");
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private LoreLines() {
    }

    /** La línea tal cual si cabe; si no, partida (pasa por texto con códigos &: solo colores y formatos). */
    static List<Component> wrap(Component line) {
        if (PlainTextComponentSerializer.plainText().serialize(line).length() <= MAX) {
            return List.of(line);
        }
        return wrapLine(LEGACY.serialize(line)).stream().map(s -> (Component) LEGACY.deserialize(s)).toList();
    }

    private static List<String> wrapLine(String line) {

        int visible = visible(line);
        // El ancho más estrecho que no añade líneas: así todas quedan parecidas.
        int lines = (visible + TARGET - 1) / TARGET;
        int width = (visible + lines - 1) / lines;
        List<String> out = greedy(line, width);
        while (out.size() > lines && width < visible) {
            out = greedy(line, ++width);
        }
        return out;
    }

    private static List<String> greedy(String line, int width) {

        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int currentVisible = 0;
        String carry = "";

        for (String word : line.split(" ")) {
            int wordVisible = visible(word);

            if (currentVisible > 0 && currentVisible + 1 + wordVisible > width) {
                String done = current.toString();
                out.add(done);
                carry = lastCodes(carry + done);
                current = new StringBuilder(carry);
                currentVisible = 0;
            }

            if (currentVisible > 0) {
                current.append(' ');
                currentVisible++;
            }
            current.append(word);
            currentVisible += wordVisible;
        }

        out.add(current.toString());
        return out;
    }

    private static int visible(String s) {
        return CODE.matcher(s).replaceAll("").length();
    }

    /** El último color y los formatos que vienen detrás: lo que sigue vigente al final del texto. */
    private static String lastCodes(String s) {

        StringBuilder codes = new StringBuilder();
        Matcher m = CODE.matcher(s);

        while (m.find()) {
            String c = m.group(1).toLowerCase();
            if (c.startsWith("#") || c.matches("[0-9a-f]") || c.equals("r")) {
                codes.setLength(0);
            }
            codes.append(m.group());
        }
        return codes.toString();
    }
}
