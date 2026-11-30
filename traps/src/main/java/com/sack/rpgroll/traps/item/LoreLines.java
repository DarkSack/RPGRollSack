package com.sack.rpgroll.traps.item;

import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parte los textos de lore para que el tooltip no se estire a lo ancho de la pantalla.
 * Solo corta las líneas de más de {@link #MAX} caracteres visibles, en líneas parejas (sin dejar una
 * palabra suelta al final), y repite el color en la línea siguiente.
 */
public final class LoreLines {

    static final int MAX = 42;
    private static final int TARGET = 38;
    private static final Pattern CODE = Pattern.compile("&(#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR])|<[^<>]+>");

    private LoreLines() {
    }

    public static List<String> wrap(String text) {

        List<String> out = new ArrayList<>();
        if (text == null) {
            return out;
        }

        for (String line : text.split("\n", -1)) {
            out.addAll(wrapLine(line));
        }
        return out;
    }

    /** Las líneas ya partidas, en componentes sin cursiva (como el resto del lore). */
    public static List<Component> components(String text) {
        return wrap(text).stream()
                .map(l -> ComponentUtils.parse(l).decoration(TextDecoration.ITALIC, false))
                .toList();
    }

    private static List<String> wrapLine(String line) {

        int visible = visible(line);
        if (visible <= MAX) {
            return List.of(line);
        }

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

    static int visible(String s) {
        return CODE.matcher(s).replaceAll("").length();
    }

    /** El último color y los formatos que vienen detrás: lo que sigue vigente al final del texto. */
    private static String lastCodes(String s) {

        StringBuilder codes = new StringBuilder();
        Matcher m = CODE.matcher(s);

        while (m.find()) {
            String code = m.group();
            if (!code.startsWith("&")) {
                continue; // las etiquetas MiniMessage no se repiten: cierran solas
            }
            String c = code.substring(1).toLowerCase();
            boolean color = c.startsWith("#") || c.matches("[0-9a-f]") || c.equals("r");
            if (color) {
                codes.setLength(0);
            }
            codes.append(code);
        }
        return codes.toString();
    }
}
