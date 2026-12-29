package com.sack.rpgroll.cooking.station;

/**
 * Lo que aporta quien encarga. Se fija al encargar: da igual que se vaya antes de que se cocine.
 *
 * @param points los de calidad: su nivel, su maestría y la suerte del pedido
 * @param speed  lo que divide el tiempo
 * @param xp     lo que multiplica la experiencia
 */
public record Hand(double points, double speed, double xp) {

    public static final Hand NONE = new Hand(0, 1, 1);
}
