package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.damage.DamagePipeline;
import com.sack.rpgroll.combat.damage.DamageRules;
import com.sack.rpgroll.combat.damage.HitInput;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** El golpe que se está dando ahora a un objetivo, desde que se llama al ataque vanilla hasta que vuelve. */
public final class Strike {

    private final Player attacker;
    private final LivingEntity target;
    private final HitInput input;
    private final DamageRules rules;
    private final double knockback;
    private double launch;
    private boolean scaled;
    private boolean landed;
    private double vanilla;
    private double raised;
    private double dealt;

    public Strike(Player attacker, LivingEntity target, HitInput input, DamageRules rules, double knockback,
                  double launch) {
        this.attacker = attacker;
        this.target = target;
        this.input = input;
        this.rules = rules;
        this.knockback = knockback;
        this.launch = launch;
    }

    /**
     * El daño vanilla pasado por la tubería, una sola vez: lo que otros plugins le hagan al mismo objetivo dentro
     * de este golpe sale como entró.
     */
    public double damage(double vanillaDamage, boolean critical) {
        if (scaled) {
            return vanillaDamage;
        }
        scaled = true;
        vanilla = vanillaDamage;
        raised = DamagePipeline.damage(vanillaDamage, critical, input, rules);
        return raised;
    }

    /** El empujón vanilla con el multiplicador del ataque (negativo atrae) y, la primera vez, su elevación. */
    public Vector push(Vector vanillaPush) {
        // «+ 0.0» para que un multiplicador 0 no deje ceros negativos.
        Vector push = new Vector(vanillaPush.getX() * knockback + 0.0,
                vanillaPush.getY() * Math.abs(knockback) + launch, vanillaPush.getZ() * knockback + 0.0);
        launch = 0;
        return push;
    }

    public void land(double finalDamage) {
        landed = true;
        dealt = finalDamage;
    }

    public boolean isBetween(Object by, Object to) {
        return by == attacker && to == target;
    }

    /** Si el objetivo es uno de los de más de un ataque en área. */
    public boolean isExtraTarget() {
        return input.targetIndex() > 0;
    }

    public Player attacker() {
        return attacker;
    }

    public LivingEntity target() {
        return target;
    }

    /** Si el golpe hizo daño y nadie lo canceló. */
    public boolean landed() {
        return landed;
    }

    /** Daño vanilla de partida, daño al salir de Combat y daño final tras todos los módulos y la armadura. */
    public double vanilla() {
        return vanilla;
    }

    public double raised() {
        return raised;
    }

    public double dealt() {
        return dealt;
    }
}
