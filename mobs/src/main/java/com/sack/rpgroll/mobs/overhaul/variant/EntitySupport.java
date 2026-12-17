package com.sack.rpgroll.mobs.overhaul.variant;

/** Qué admite un tipo de entidad vanilla en el overhaul ({@code vanilla-entities.yml}). */
public enum EntitySupport {
    /** Admite variantes: stats, aspecto, habilidades y botín. */
    VARIANTS,
    /** Solo aspecto y botín; ni stats ni IA (dragón, wither). */
    COSMETIC,
    /** Nada (no son criaturas o no aparecen solas). */
    EXCLUDED
}
