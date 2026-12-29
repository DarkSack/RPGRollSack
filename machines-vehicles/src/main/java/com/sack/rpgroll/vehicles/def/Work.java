package com.sack.rpgroll.vehicles.def;

import org.bukkit.Material;

import java.util.List;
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
 * @param boom    para {@code ARM}, en bloques y sin escalar: largo de la pluma y del segundo tramo. Para {@code WINCH}, el del cable; para {@code PLATFORM}, lo que sube; para {@code SORT}, a qué distancia busca cofres
 * @param shape   cómo es el brazo
 * @param fell    al tocar un tronco o una hoja se lleva el árbol entero
 * @param replant y planta otro igual, si lleva el brote en la bodega
 * @param lift    en vez de cavar, levanta un cofre con lo de dentro y lo posa en otro sitio
 * @param load    y también bloques sueltos, en cubos de hasta ese lado; 0 = son horquillas, solo cofres
 * @param hoist   y también otra máquina, entera
 * @param level   al encenderla se fija la altura: corta y rellena a esa cota, no a la de sus ruedas
 * @param pour    en vez de cavar, vierte bloques de la bodega y llena desde el fondo el hueco al que apunta
 * @param swap    para {@code PLACE}: pica lo que haya en el sitio; sin él, solo ocupa huecos
 * @param once    para {@code PLACE}: una columna y se para
 * @param devices para {@code PLACE}: los bloques de Utilities que también tiende, por id; con {@code *} al final, todos los que empiecen así
 * @param mix     lo que gasta cada mezcla de {@code MIX}; el tinte y lo que sale van en {@code convert}
 * @param recipes para {@code PROCESS}: las máquinas de Utilities de las que toma las recetas, por id
 * @param batch   y cuántas hace a la vez
 */
public record Work(Type type, int width, int height, int from, Materials only, boolean fill, Map<Material, Material> convert, double boom, double stick,
                   Shape shape, boolean fell, boolean replant, boolean lift, int load, boolean hoist,
                   boolean level, boolean pour, boolean swap, boolean once, List<String> devices, Mix mix, List<String> recipes, int batch) {
    /** Cada mezcla gasta {@code with} y {@code water} mB de {@code fluid}, y da {@code amount} bloques. */
    public record Mix(Map<Material, Integer> with, String fluid, int water, int amount) {}

    /**
     * {@code DIG}: pica lo de delante. {@code ARM}: un brazo, que lleva a donde mira el piloto el {@code HEAD} de la ranura {@code tool}.
     * {@code CONVERT}: cambia el suelo que pisa. {@code DUMP}: suelta la bodega por detrás. {@code PUMP}: llena y vacía el depósito.
     * {@code HITCH}: engancha otro vehículo. {@code WINCH}: tira de otro, o de sí mismo, con un cable. {@code PLATFORM}: sube al piloto.
     * {@code PLACE}: pone bloques de la bodega. {@code MIX}: los amasa con lo que lleve.
     * {@code LINE}: pinta rayas en la carretera, con tinte de la bodega.
     * {@code PROCESS}: hace recetas de Utilities con lo de su bodega. {@code SORT}: reparte la bodega por los cofres de alrededor.
     */
    public enum Type { DIG, ARM, HEAD, CONVERT, DUMP, PUMP, HITCH, WINCH, PLATFORM, PLACE, MIX, PROCESS, SORT, LINE;

        /** Si sigue sola cuando el piloto se baja. */
        public boolean alone() { return this == PROCESS || this == SORT; }
    }

    /**
     * {@code JOINTED}: dos tramos con codo. {@code CABLE}: el segundo es un cable que se estira y la pluma no baja. {@code TELESCOPIC}: el segundo
     * sale recto del primero. {@code MAST}: un mástil; el cabezal sube hasta {@code stick} y sale hasta {@code boom}.
     * {@code CRANE}: la pluma sube y baja y el cable cuelga de su punta, de hasta {@code stick}. {@code JIB}: la pluma no se inclina y un carro
     * la recorre. {@code GANTRY}: un puente que va y viene, con su carro; {@code boom} es lo que alcanza a cada lado.
     */
    public enum Shape {
        JOINTED, CABLE, TELESCOPIC, MAST, CRANE, JIB, GANTRY;

        /** Si solo alcanza lo que tiene de frente. */
        public boolean narrow() { return this == TELESCOPIC || this == MAST; }

        /** Si el gancho cuelga de un cable vertical. */
        public boolean hangs() { return this == CRANE || this == JIB || this == GANTRY; }
    }
}
