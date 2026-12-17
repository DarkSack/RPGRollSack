package com.sack.rpgroll.mobs.engine;

/**
 * Marca el daño que el plugin hace en nombre de un mob (habilidades, mordisco
 * de la IA, reflejo): ya trae su cifra, así que no se sustituye por el
 * {@code damage} de la definición como un golpe vanilla. Un solo hilo (el
 * principal).
 */
public final class ScriptedDamage {

    /** Etiqueta de los proyectiles de una habilidad, que golpean más tarde. */
    public static final String PROJECTILE_TAG = "rpgroll_scripted";

    private static int depth;

    private ScriptedDamage() {
    }

    public static void run(Runnable damage) {
        depth++;
        try {
            damage.run();
        } finally {
            depth--;
        }
    }

    public static boolean active() {
        return depth > 0;
    }

}
