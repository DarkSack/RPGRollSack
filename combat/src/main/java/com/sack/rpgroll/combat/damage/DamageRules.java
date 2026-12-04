package com.sack.rpgroll.combat.damage;

/**
 * Las reglas de daño de la config.
 *
 * @param removeVanillaCritical quita el ×1,5 vanilla de golpear cayendo: los ataques de salto ya llevan el suyo
 * @param busyOffHand           multiplicador de {@link HitInput#busyOffHand()}
 * @param exhausted             multiplicador de {@link HitInput#exhausted()}
 * @param falloff               lo que pierde cada objetivo respecto al anterior (0,2 = un 20 % del daño)
 * @param falloffFloor          mínimo que recibe un objetivo secundario
 * @param pve                   multiplicador contra criaturas
 * @param pvp                   multiplicador contra jugadores
 * @param maxHit                tope por golpe antes de los demás módulos; 0 = sin tope
 */
public record DamageRules(boolean removeVanillaCritical, double busyOffHand, double exhausted, double falloff,
        double falloffFloor, double pve, double pvp, double maxHit) {
}
