package com.sack.rpgroll.traps.access;

/**
 * Qué bloque sirve para camuflar una trampa de jugador: un cubo sólido y opaco, sin gravedad (la arena caería y
 * dejaría la trampa a la vista), sin tile entity (cofres, hornos: el clic los abriría) y que no sea el bloque de
 * otra trampa (se confundiría con una trampa de verdad).
 */
public final class CamouflageRules {

    private CamouflageRules() {
    }

    public static boolean allowed(boolean solid, boolean occluding, boolean gravity, boolean tileEntity,
                                  boolean isTrapBlock) {
        return solid && occluding && !gravity && !tileEntity && !isTrapBlock;
    }
}
