package com.sack.rpgroll.mobs.overhaul.action;

import org.bukkit.GameRule;
import org.bukkit.World;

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

    /**
     * ¿Puede la explosión poner bloques? No si se canceló ni si las
     * protecciones vaciaron su lista; una variante que no rompe nada la vacía
     * ella misma, y entonces decide la comprobación de cada celda.
     */
    public static boolean allowsBlocks(int remainingBlocks, boolean cancelled, boolean breaksNothing) {
        return !cancelled && (breaksNothing || remainingBlocks > 0);
    }

    /** ¿Pueden las criaturas tocar bloques en este mundo? */
    public static boolean griefing(World world) {
        return !Boolean.FALSE.equals(world.getGameRuleValue(GameRule.MOB_GRIEFING));
    }

    /** {@code body} para ejecutar más tarde con la decisión de la explosión de ahora. */
    public static Runnable later(Runnable body) {
        boolean capturedActive = active;
        boolean capturedAllowed = blocksAllowed;
        return () -> within(capturedActive, capturedAllowed, body);
    }

    public static void run(boolean allowed, Runnable body) {
        within(true, allowed, body);
    }

    /** Ejecuta {@code body} dentro de una explosión con {@code allowedBlocks} bloques supervivientes. */
    public static void run(int allowedBlocks, boolean cancelled, Runnable body) {
        run(allowsBlocks(allowedBlocks, cancelled, false), body);
    }

    private static void within(boolean scopeActive, boolean allowed, Runnable body) {
        boolean previousActive = active;
        boolean previousAllowed = blocksAllowed;
        active = scopeActive;
        blocksAllowed = allowed;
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
