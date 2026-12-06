package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;

/** Qué ataque sale según el movimiento. Un especial que la familia no tiene cae al siguiente y, al final, al combo. */
public final class AttackSelector {

    public record Choice(AttackKind kind, AttackDef attack) {
    }

    private AttackSelector() {
    }

    public static Choice select(Moveset moveset, Stance stance, boolean dualWield, int combo, double plungeMinFall) {
        return select(moveset, stance, dualWield, combo, plungeMinFall, false);
    }

    /** @param counter está abierta la ventana de contraataque: sale el de la familia, si tiene */
    public static Choice select(Moveset moveset, Stance stance, boolean dualWield, int combo, double plungeMinFall,
                                boolean counter) {

        if (counter && has(moveset, AttackKind.COUNTER)) {
            return special(moveset, AttackKind.COUNTER);
        }
        if (stance.airborne() && stance.fallDistance() >= plungeMinFall && has(moveset, AttackKind.PLUNGE)) {
            return special(moveset, AttackKind.PLUNGE);
        }
        if (stance.airborne() && has(moveset, AttackKind.JUMP)) {
            return special(moveset, AttackKind.JUMP);
        }
        if (stance.sneaking() && has(moveset, AttackKind.HEAVY)) {
            return special(moveset, AttackKind.HEAVY);
        }
        if (stance.sprinting() && has(moveset, AttackKind.SPRINT)) {
            return special(moveset, AttackKind.SPRINT);
        }
        var attacks = moveset.combo(dualWield);
        return new Choice(AttackKind.LIGHT, attacks.get(combo % attacks.size()));
    }

    private static boolean has(Moveset moveset, AttackKind kind) {
        return moveset.special().containsKey(kind);
    }

    private static Choice special(Moveset moveset, AttackKind kind) {
        return new Choice(kind, moveset.special().get(kind));
    }
}
