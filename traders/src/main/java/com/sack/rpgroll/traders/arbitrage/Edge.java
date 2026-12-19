package com.sack.rpgroll.traders.arbitrage;

import java.util.Map;

/**
 * Una forma de convertir cosas: gastando todos los {@code inputs} se obtienen {@code amount} de {@code output}.
 * Los nodos son {@code tipo:id} y {@code money:<moneda>}.
 *
 * @param label    para enseñarlo; null = paso interno («cualquiera de estos ítems»), que no se enseña
 * @param tradeKey {@code comerciante/intercambio}; null si es una receta o una tienda
 */
public record Edge(String label, String tradeKey, Map<String, Double> inputs, String output, double amount) {

    public Edge {
        inputs = Map.copyOf(inputs);
    }
}
