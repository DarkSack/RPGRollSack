package com.sack.rpgroll.traders.spawn;

import java.util.Set;

/** Lo que hace falta saber del terreno para buscar sitio. Solo se pregunta por columnas con {@link #loaded}. */
public interface Terrain {

    boolean loaded(int x, int z);

    int minY();

    int maxY();

    /** El bloque más alto de la columna, sin contar hojas. */
    int highestY(int x, int z);

    /** ¿Tiene techo de roca, como el Nether? Ahí el bloque más alto no es el suelo. */
    boolean roofed();

    /** ¿Se puede estar de pie encima, sin daño? */
    boolean floor(int x, int y, int z);

    /** ¿Cabe un cuerpo ahí, sin líquidos ni nada que haga daño? */
    boolean free(int x, int y, int z);

    int light(int x, int y, int z);

    int skyLight(int x, int y, int z);

    /** En una de Minecraft, o junto a una construida por un jugador. */
    boolean inStructure(int x, int y, int z, Set<String> ids);
}
