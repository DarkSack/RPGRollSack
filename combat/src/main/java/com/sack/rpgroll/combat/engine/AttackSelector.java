package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;

import java.util.function.Predicate;

/** Qué ataque sale según el movimiento. Un especial que la familia no tiene cae al siguiente y, al final, al combo. */
public final class AttackSelector {

    public record Choice(AttackKind kind, AttackDef attack) {
    }

    private AttackSelector() {
    }

    public static Choice select(Moveset moveset, Stance stance, boolean dualWield, int combo, double plungeMinFall) {
        return select(moveset, stance, dualWield, combo, plungeMinFall, false);
    }

    public static Choice select(Moveset moveset, Stance stance, boolean dualWield, int combo, double plungeMinFall,
                                boolean counter) {
        return select(moveset, stance, dualWield, combo, plungeMinFall, counter, Integer.MAX_VALUE);
    }

    /**
     * @param counter está abierta la ventana de contraataque: sale el de la familia, si tiene
     * @param mastery nivel de maestría del jugador en la familia: lo que pide más no sale
     */
    public static Choice select(Moveset moveset, Stance stance, boolean dualWield, int combo, double plungeMinFall,
                                boolean counter, int mastery) {

        Predicate<AttackKind> has = kind -> {
            AttackDef attack = moveset.special().get(kind);
            return attack != null && attack.unlockedAt(mastery);
        };
        if (counter && has.test(AttackKind.COUNTER)) {
            return special(moveset, AttackKind.COUNTER);
        }
        if (stance.airborne() && stance.fallDistance() >= plungeMinFall && has.test(AttackKind.PLUNGE)) {
            return special(moveset, AttackKind.PLUNGE);
        }
        if (stance.airborne() && has.test(AttackKind.JUMP)) {
            return special(moveset, AttackKind.JUMP);
        }
        if (stance.sneaking() && has.test(AttackKind.HEAVY)) {
            return special(moveset, AttackKind.HEAVY);
        }
        if (stance.sprinting() && has.test(AttackKind.SPRINT)) {
            return special(moveset, AttackKind.SPRINT);
        }
        var attacks = moveset.combo(dualWield, mastery);
        return new Choice(AttackKind.LIGHT, attacks.get(combo % attacks.size()));
    }

    private static Choice special(Moveset moveset, AttackKind kind) {
        return new Choice(kind, moveset.special().get(kind));
    }
}
