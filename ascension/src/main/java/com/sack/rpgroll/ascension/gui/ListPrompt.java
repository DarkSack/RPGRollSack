package com.sack.rpgroll.ascension.gui;

import java.util.Arrays;
import java.util.List;

/** Formato de línea de chat para listas: valor1, valor2. Sin espacios sobrantes ni huecos; "" es la lista vacía. */
final class ListPrompt {

    private ListPrompt() {
    }

    static List<String> parse(String line) {
        return Arrays.stream(line.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }
}
