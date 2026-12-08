package com.sack.rpgroll.combat.mastery;

/**
 * Lo que dan la maestría y su árbol. Todos son fracciones (0,05 = 5 %) salvo {@code PARRY}, que son ticks.
 * {@code DAMAGE} sube el daño de los ataques; los demás bajan un coste: la stamina de los ataques, la de la guardia y
 * la de la esquiva, y la recarga de las técnicas.
 */
public enum Bonus {
    DAMAGE, STAMINA, GUARD, PARRY, DODGE, TECHNIQUE
}
