package com.sack.rpgroll.combat.model;

import java.util.List;

/**
 * Un ataque de una familia. Los tiempos van en ticks de servidor y los multiplicadores, sobre el daño del arma.
 *
 * @param windup       preparación hasta el primer impacto
 * @param hits         impactos que da
 * @param hitInterval  ticks entre impactos
 * @param recovery     recuperación tras el último impacto
 * @param knockback    multiplica el retroceso; negativo atrae
 * @param launch       velocidad vertical que añade al objetivo
 * @param lunge        impulso del atacante hacia delante en el primer impacto
 * @param maxTargets   objetivos como mucho por impacto
 * @param backstab     multiplicador por la espalda
 * @param unstoppable  un golpe recibido no corta la preparación
 * @param offHand      lo da la mano secundaria (solo cambia el brazo que se mueve)
 * @param chargeTicks  ticks agachado para la carga completa; 0 = no se carga
 * @param chargeDamage multiplicador con la carga completa
 * @param guardDamage  multiplica la stamina que cuesta parar este ataque
 * @param mastery      nivel de maestría de la familia que pide; 0 = siempre
 * @param cooldown     ticks hasta poder repetirlo; lo usan las técnicas
 * @param heal         parte del daño hecho que cura al atacante, de 0 a 1
 * @param spell        hechizo de RPGRoll-Magic que lanza al empezar, o null
 */
public record AttackDef(String id, HitShape shape, int windup, int hits, int hitInterval, int recovery,
        double damage, double knockback, double launch, double lunge, double stamina, int maxTargets,
        double backstab, boolean unstoppable, boolean offHand, int chargeTicks, double chargeDamage,
        List<OnHit> onHit, String sound, double guardDamage, int mastery, int cooldown, double heal, String spell) {

    public AttackDef {
        onHit = List.copyOf(onHit);
    }

    /** Si un jugador con este nivel de maestría puede hacerlo. */
    public boolean unlockedAt(int level) {
        return level >= mastery;
    }

    /** Multiplicador tras {@code ticks} agachado: sube en línea recta hasta {@code chargeDamage}. */
    public double chargeAt(long ticks) {
        if (chargeTicks <= 0) {
            return 1;
        }
        return 1 + (chargeDamage - 1) * Math.clamp((double) ticks / chargeTicks, 0, 1);
    }

    /** El mismo ataque con otro alcance y otro ritmo ({@code speed} 2 = la mitad de ticks). */
    public AttackDef tuned(double reach, double speed) {
        return timed(shape.scaled(reach), paced(windup, speed), paced(hitInterval, speed), paced(recovery, speed));
    }

    /** El mismo ataque con otros ticks. */
    public AttackDef timed(int windup, int hitInterval, int recovery) {
        return timed(shape, windup, hitInterval, recovery);
    }

    /** Lo que dura entero, en ticks. */
    public int ticks() {
        return windup + (hits - 1) * hitInterval + recovery;
    }

    private AttackDef timed(HitShape shape, int windup, int hitInterval, int recovery) {
        return new AttackDef(id, shape, windup, hits, hitInterval, recovery, damage, knockback, launch,
                lunge, stamina, maxTargets, backstab, unstoppable, offHand, chargeTicks, chargeDamage, onHit, sound,
                guardDamage, mastery, cooldown, heal, spell);
    }

    /** El mismo ataque, imparable: así sale un contraataque. */
    public AttackDef unstoppableCopy() {
        return new AttackDef(id, shape, windup, hits, hitInterval, recovery, damage, knockback, launch, lunge, stamina,
                maxTargets, backstab, true, offHand, chargeTicks, chargeDamage, onHit, sound, guardDamage, mastery, cooldown,
                heal, spell);
    }

    /** {@code ticks} a otro ritmo; nunca menos de uno. */
    public static int paced(int ticks, double speed) {
        return (int) Math.max(1, Math.round(ticks / speed));
    }

    public static Builder builder(String id, HitShape shape) {
        return new Builder(id, shape);
    }

    /** Los valores de fábrica de un ataque ligero; el YAML pisa los que trae. */
    public static final class Builder {

        private final String id;
        private final HitShape shape;
        private int windup = 3;
        private int hits = 1;
        private int hitInterval = 3;
        private int recovery = 8;
        private double damage = 1;
        private double knockback = 1;
        private double launch;
        private double lunge;
        private double stamina = 3;
        private int maxTargets = 3;
        private double backstab = 1;
        private boolean unstoppable;
        private boolean offHand;
        private int chargeTicks;
        private double chargeDamage = 1;
        private List<OnHit> onHit = List.of();
        private String sound;
        private double guardDamage = 1;
        private int mastery;
        private int cooldown;
        private double heal;
        private String spell;

        private Builder(String id, HitShape shape) {
            this.id = id;
            this.shape = shape;
        }

        public Builder windup(int v) {
            windup = v;
            return this;
        }

        public Builder hits(int v) {
            hits = v;
            return this;
        }

        public Builder hitInterval(int v) {
            hitInterval = v;
            return this;
        }

        public Builder recovery(int v) {
            recovery = v;
            return this;
        }

        public Builder damage(double v) {
            damage = v;
            return this;
        }

        public Builder knockback(double v) {
            knockback = v;
            return this;
        }

        public Builder launch(double v) {
            launch = v;
            return this;
        }

        public Builder lunge(double v) {
            lunge = v;
            return this;
        }

        public Builder stamina(double v) {
            stamina = v;
            return this;
        }

        public Builder maxTargets(int v) {
            maxTargets = v;
            return this;
        }

        public Builder backstab(double v) {
            backstab = v;
            return this;
        }

        public Builder unstoppable(boolean v) {
            unstoppable = v;
            return this;
        }

        public Builder offHand(boolean v) {
            offHand = v;
            return this;
        }

        public Builder charge(int ticks, double multiplier) {
            chargeTicks = ticks;
            chargeDamage = multiplier;
            return this;
        }

        public Builder onHit(List<OnHit> v) {
            onHit = v;
            return this;
        }

        public Builder sound(String v) {
            sound = v;
            return this;
        }

        public Builder guardDamage(double v) {
            guardDamage = v;
            return this;
        }

        public Builder mastery(int v) {
            mastery = v;
            return this;
        }

        public Builder cooldown(int v) {
            cooldown = v;
            return this;
        }

        public Builder heal(double v) {
            heal = v;
            return this;
        }

        public Builder spell(String v) {
            spell = v;
            return this;
        }

        public AttackDef build() {
            return new AttackDef(id, shape, windup, hits, hitInterval, recovery, damage, knockback, launch, lunge,
                    stamina, maxTargets, backstab, unstoppable, offHand, chargeTicks, chargeDamage, onHit, sound,
                    guardDamage, mastery, cooldown, heal, spell);
        }
    }
}
