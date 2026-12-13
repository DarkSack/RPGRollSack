package com.sack.rpgroll.traders.model;

/** @param currency id de moneda de Economy; null = la moneda por defecto (o la de Vault). */
public record PriceDef(String currency, double base, double min, double max) {
}
