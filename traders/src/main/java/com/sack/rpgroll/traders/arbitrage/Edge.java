package com.sack.rpgroll.traders.arbitrage;

import java.util.Map;

/**
 * Una forma de convertir cosas: gastando todos los {@code inputs} se obtienen {@code amount} de {@code output}.
 * Los nodos son {@code tipo:id}, {@code money:<moneda>} y, para «cualquiera de estos ítems», sus referencias unidas
 * con {@code |}.
 *
 * @param label    para enseñarlo; null = paso interno (elegir una de las opciones de una receta)
 * @param tradeKey {@code comerciante/intercambio}; null si es una receta o una tienda
 * @param maxUses  cuántas veces se puede antes de agotarse; 0 = sin límite
 */
public record Edge(String label, String tradeKey, int maxUses, Map<String, Double> inputs, String output,
                   double amount) {

    static final String MONEY = "money:";

    public Edge {
        inputs = Map.copyOf(inputs);
    }
}
