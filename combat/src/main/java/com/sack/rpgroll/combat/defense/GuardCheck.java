package com.sack.rpgroll.combat.defense;

import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.model.Guard;

/** Qué pasa con un golpe que llega a alguien en guardia. Sin Bukkit: se le dice todo lo que importa. */
public final class GuardCheck {

    public enum Outcome {
        /** La guardia no lo cubre: entra como siempre. */
        NONE,
        BLOCK,
        PARRY,
        /** Se para, pero no hay stamina para pagarlo: la guardia cae. */
        BREAK
    }

    /**
     * @param shield        el ítem para por su cuenta (escudo); si no, es un arma y para Combat
     * @param shieldBlocked lo que paró vanilla con el escudo; 0 = no lo paró
     * @param degrees       grados entre donde mira el defensor y de donde viene el golpe
     * @param damage        daño del golpe antes de la guardia
     * @param activeTicks   ticks desde que la guardia funciona; negativo = todavía no
     * @param parryAllowed  la guardia no se subió justo después de la anterior
     * @param projectile    es un proyectil
     * @param guardDamage   multiplicador del atacante ({@code guard-damage}); 1 si no es un ataque de Combat
     * @param stamina       la que tiene el defensor
     */
    public record Hit(boolean shield, double shieldBlocked, double degrees, double damage, int activeTicks,
            boolean parryAllowed, boolean projectile, double guardDamage, double stamina) {

        public Hit withDegrees(double v) {
            return new Hit(shield, shieldBlocked, v, damage, activeTicks, parryAllowed, projectile, guardDamage,
                    stamina);
        }

        public Hit withActive(int v) {
            return new Hit(shield, shieldBlocked, degrees, damage, v, parryAllowed, projectile, guardDamage, stamina);
        }

        public Hit withGuardDamage(double v) {
            return new Hit(shield, shieldBlocked, degrees, damage, activeTicks, parryAllowed, projectile, v, stamina);
        }

        public Hit withStamina(double v) {
            return new Hit(shield, shieldBlocked, degrees, damage, activeTicks, parryAllowed, projectile, guardDamage,
                    v);
        }
    }

    /** @param blocked daño que no entra; {@code cost} stamina que cuesta */
    public record Result(Outcome outcome, double blocked, double cost) {

        static final Result NONE = new Result(Outcome.NONE, 0, 0);
    }

    private GuardCheck() {
    }

    public static Result resolve(Guard guard, CombatSettings.Defense rules, Hit hit) {

        boolean covered = hit.shield() ? hit.shieldBlocked() > 0
                : hit.activeTicks() >= 0 && guard.covers(hit.degrees());
        if (!covered || hit.projectile() && !rules.guardProjectiles()) {
            return Result.NONE;
        }
        if (rules.parryEnabled() && hit.parryAllowed() && guard.parryWindow() > 0 && hit.activeTicks() >= 0
                && hit.activeTicks() <= guard.parryWindow()) {
            return new Result(Outcome.PARRY, hit.damage(), 0);
        }

        double blocked = hit.shield() ? hit.shieldBlocked() : hit.damage() * guard.reduction();
        double cost = blocked * rules.guardStaminaPerDamage() * guard.stamina() * hit.guardDamage();
        return new Result(cost > hit.stamina() ? Outcome.BREAK : Outcome.BLOCK, blocked, cost);
    }
}
