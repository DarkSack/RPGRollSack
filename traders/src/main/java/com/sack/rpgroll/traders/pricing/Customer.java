package com.sack.rpgroll.traders.pricing;

import org.bukkit.Location;

import java.util.UUID;

/**
 * Quién pregunta el precio.
 *
 * @param discount fracción a su favor (0.10 = un 10 % mejor para él); negativa, en contra. Sin recortar
 * @param at       dónde está, para la región y la estación del mercado de Economy; puede ser null
 */
public record Customer(UUID id, double discount, Location at) {
}
