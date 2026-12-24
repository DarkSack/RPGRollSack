package com.sack.rpgroll.mobs.flight;

/**
 * Cómo vuela una criatura ({@code flight:} en su archivo).
 *
 * @param height           bloques sobre el suelo
 * @param speed            bloques por tick
 * @param airMillis        lo más que está arriba seguido
 * @param groundMillis     lo menos que está abajo entre vuelos
 * @param knockDownPercent % de su vida que, quitado en el aire, la tira aturdida; 0, nunca
 */
public record FlightDefinition(double height, double speed, long airMillis, long groundMillis,
        double knockDownPercent, long stunnedMillis) {

    public FlightDefinition {
        // La arena de un altar acaba a 16 bloques de alto.
        height = Math.clamp(height, 3, 14);
        speed = Math.clamp(speed, 0.1, 1.5);
        airMillis = Math.max(1000, airMillis);
        groundMillis = Math.max(1000, groundMillis);
        knockDownPercent = Math.clamp(knockDownPercent, 0, 100);
        stunnedMillis = Math.max(0, stunnedMillis);
    }

}
