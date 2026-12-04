package com.sack.rpgroll.combat.weapon;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.Moveset;

/** Un arma con su familia ya resuelta. */
public record Weapon(WeaponDef def, Moveset family) {

    /** El ataque con el alcance y el ritmo de esta arma. */
    public AttackDef tune(AttackDef attack) {
        return attack.tuned(def.reach(), def.speed());
    }
}
