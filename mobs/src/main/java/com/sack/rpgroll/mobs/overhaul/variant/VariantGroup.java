package com.sack.rpgroll.mobs.overhaul.variant;

/** Quién gobierna una variante y de qué topes de {@code performance.yml} gasta. */
public enum VariantGroup {

    /** Variante de un enemigo. */
    HOSTILE,

    /** Variante de un animal u otra criatura pacífica: la gobierna {@code overhaul.fauna}. */
    FAUNA,

    /** Criatura que no existe en Minecraft ({@code original: true}): no sustituye a nadie. */
    ORIGINAL,

    /** Con modificadores de élite, sea vanilla o variante: se cuenta en unos topes aparte. */
    ELITE
}
