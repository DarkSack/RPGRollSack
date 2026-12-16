package com.sack.rpgroll.mobs.overhaul.action;

/**
 * Lo que una acción necesita saber de la explosión en curso: si quedaron
 * bloques tras las protecciones. Fuera de una explosión, {@link #active()}
 * es falso y las acciones de bloque se rigen solo por sus propias reglas.
 * Todo en el hilo principal.
 */
public final class ExplosionScope {

    private static boolean active;
    private static boolean blocksAllowed;

    private ExplosionScope() {
    }

    /** Ejecuta {@code body} dentro de una explosión con {@code allowedBlocks} bloques supervivientes. */
    public static void run(int allowedBlocks, boolean cancelled, Runnable body) {
        boolean previousActive = active;
        boolean previousAllowed = blocksAllowed;
        active = true;
        blocksAllowed = !cancelled && allowedBlocks > 0;
        try {
            body.run();
        } finally {
            active = previousActive;
            blocksAllowed = previousAllowed;
        }
    }

    public static boolean active() {
        return active;
    }

    /** Dentro de una explosión: ¿las protecciones dejaron algún bloque? Fuera: siempre true. */
    public static boolean blocksAllowed() {
        return !active || blocksAllowed;
    }

}
