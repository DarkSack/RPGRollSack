package com.sack.rpgroll.vehicles.def;

import org.bukkit.Material;

import java.util.Map;

/**
 * Lo que hace una herramienta encendida.
 *
 * @param width   ancho en bloques; 0 = el del túnel del vehículo
 * @param height  alto en bloques; 0 = el del túnel del vehículo
 * @param from    desde qué altura pica, contando desde el suelo: -3 = tres bloques por debajo
 * @param only    lo único que pica; vacía = todo lo que su dureza alcance
 * @param fill    tapa los huecos del suelo con lo que haya en la bodega
 * @param convert en qué cambia cada bloque del suelo
 * @param boom    para {@code ARM}, en bloques y sin escalar: largo de la pluma y del segundo tramo
 * @param cable   el segundo tramo es un cable que se estira y la pluma no baja
 */
public record Work(Type type, int width, int height, int from, Materials only, boolean fill, Map<Material, Material> convert, double boom, double stick,
                   boolean cable) {
    /**
     * {@code DIG}: pica lo de delante. {@code ARM}: un brazo, que lleva a donde mira el piloto el {@code HEAD} de la ranura {@code tool}.
     * {@code CONVERT}: cambia el suelo que pisa.
     */
    public enum Type { DIG, ARM, HEAD, CONVERT }
}
