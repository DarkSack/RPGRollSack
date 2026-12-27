package com.sack.rpgroll.vehicles.def;

/**
 * Una pieza visible: su modelo y su centro, con el frente hacia +z. En un vehículo se mide desde el suelo; en un módulo, desde su ranura.
 *
 * @param radius en bloques y sin escalar: para {@code WHEEL}, el radio de lo que rueda; para {@code LOAD}, la mitad de su alto
 * @param fixed  en un vehículo con torreta, si se queda quieta con el chasis
 */
public record Part(String model, Spin spin, double x, double y, double z, double scale, double radius, boolean fixed) {
    /**
     * Cómo se anima. {@code TRACK} (al andar), {@code CHAIN} (al trabajar) y {@code LIGHT} (con las luces) cambian al modelo {@code _on};
     * {@code BRAKE}, además, a {@code _brake} al frenar. {@code BOOM}, {@code STICK} y {@code BUCKET} son las piezas de un brazo.
     * {@code TROLLEY} va donde nace el cable. {@code CABLE} es el del cabrestante: se estira hasta lo que tira. {@code RISE} sube con la
     * plataforma y {@code SCISSOR} se estira de su ranura a ella.
     * {@code TIP} se levanta por su ranura al volcar, y {@code LOAD} además crece con lo que hay en la bodega.
     */
    public enum Spin {
        NONE, WHEEL, DRILL, TRACK, CHAIN, LIGHT, BRAKE, FAN, RADAR, BOOM, STICK, BUCKET, TROLLEY, TIP, LOAD, CABLE, RISE, SCISSOR;

        public boolean arm() {
            return this == BOOM || this == STICK || this == BUCKET || this == TROLLEY;
        }
    }
}
