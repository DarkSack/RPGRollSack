package com.sack.rpgroll.traps.access;

/**
 * Qué bloque sirve para camuflar una trampa de jugador: un cubo sólido y opaco, sin gravedad (la arena caería y
 * dejaría la trampa a la vista), sin tile entity (cofres, hornos: el clic los abriría), que no sea el bloque de
 * otra trampa (se confundiría con una trampa de verdad), ni inflamable ni TNT (arderían o se encenderían y la trampa
 * quedaría registrada sobre aire).
 */
public final class CamouflageRules {

    private CamouflageRules() {
    }

    /** VANILLA: el clic sigue como en cualquier bloque; INVALID: se cancela y se avisa; APPLY: se camufla. */
    public enum Outcome { VANILLA, INVALID, APPLY }

    public static boolean allowed(boolean solid, boolean occluding, boolean gravity, boolean tileEntity,
                                  boolean isTrapBlock, boolean burnable, boolean tnt) {
        return solid && occluding && !gravity && !tileEntity && !isTrapBlock && !burnable && !tnt;
    }

    /**
     * Solo Mayús + clic derecho camufla (sin Mayús se construye contra la trampa como siempre). Un ítem con datos
     * (torreta, otra trampa) nunca se gasta como camuflaje: volvería como el material pelado.
     */
    public static Outcome decide(boolean sneaking, boolean hasMeta, boolean materialAllowed) {
        if (!sneaking) {
            return Outcome.VANILLA;
        }
        return hasMeta || !materialAllowed ? Outcome.INVALID : Outcome.APPLY;
    }
}
