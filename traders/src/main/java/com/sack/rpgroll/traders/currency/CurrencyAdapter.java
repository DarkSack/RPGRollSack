package com.sack.rpgroll.traders.currency;

import java.util.UUID;

/**
 * Cobrar y pagar en una moneda. {@code currency} null = la moneda por defecto. {@code buying} = el jugador compra
 * (para el tipo de movimiento en el libro de Economy). Nunca lanza: un fallo es {@link CurrencyResult#UNAVAILABLE}.
 */
public interface CurrencyAdapter {

    String name();

    /** ¿Puede pagar {@code amount}? SUCCESS si sí; si no, por qué no (sin dinero no es lo mismo que sin respuesta). */
    CurrencyResult check(UUID player, String currency, double amount);

    CurrencyResult withdraw(UUID player, String currency, double amount, boolean buying, String description);

    CurrencyResult deposit(UUID player, String currency, double amount, boolean buying, String description);

    String format(String currency, double amount);

    /** Con qué comparar dos monedas: el id real de {@code currency}. Sin Economy solo hay una. */
    default String id(String currency) {
        return "";
    }

    /** ¿Se puede cobrar o pagar algo? NoCurrency dice que no. */
    default boolean available() {
        return true;
    }
}
