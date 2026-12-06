package com.sack.rpgroll.combat.damage;

/**
 * El orden del daño de Combat: base vanilla → quitar el crítico vanilla → todos los multiplicadores → tope.
 * Lo que sale entra en el resto de módulos (core, Items, Enchantments, Mobs…) como cualquier otro golpe.
 */
public final class DamagePipeline {

    private static final double VANILLA_CRITICAL = 1.5;

    private DamagePipeline() {
    }

    /** Por cuánto se multiplica este golpe. */
    public static double scale(HitInput hit, DamageRules rules) {

        double scale = hit.attack() * hit.weapon() * hit.charge() * hit.backstab() * hit.counter();

        if (hit.busyOffHand()) {
            scale *= rules.busyOffHand();
        }
        if (hit.exhausted()) {
            scale *= rules.exhausted();
        }
        if (hit.targetIndex() > 0) {
            scale *= Math.max(rules.falloffFloor(), 1 - rules.falloff() * hit.targetIndex());
        }
        return scale * (hit.playerVictim() ? rules.pvp() : rules.pve());
    }

    public static double damage(double vanilla, boolean vanillaCritical, HitInput hit, DamageRules rules) {

        double base = vanillaCritical && rules.removeVanillaCritical() ? vanilla / VANILLA_CRITICAL : vanilla;
        double damage = Math.max(0, base * scale(hit, rules));
        return rules.maxHit() > 0 ? Math.min(rules.maxHit(), damage) : damage;
    }
}
