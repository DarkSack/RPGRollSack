package com.sack.rpgroll.traders.spawn;

import java.util.Set;

/** Las construcciones de los jugadores que atraen comerciantes, por su clave ({@code structures:caseta}). */
public interface Builds {

    Builds NONE = new Builds() {
        @Override
        public Set<String> near(String world, int x, int z, int radius) {
            return Set.of();
        }

        @Override
        public boolean at(String world, int x, int y, int z, Set<String> ids) {
            return false;
        }
    };

    Set<String> near(String world, int x, int z, int radius);

    /** ¿Es ese un buen sitio para un comerciante de una de esas? Dentro o a su puerta. */
    boolean at(String world, int x, int y, int z, Set<String> ids);
}
