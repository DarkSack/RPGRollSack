package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.common.stat.Stats;
import com.sack.rpgroll.magic.api.CreatureCast;
import com.sack.rpgroll.magic.core.MagicSchool;
import com.sack.rpgroll.magic.core.Spell;
import com.sack.rpgroll.magic.core.SpellCatalyst;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Estado mutable de UN cast en curso — se pasa de componente en componente
 * a medida que {@code SpellCastEngine} avanza el pipeline. {@code
 * currentLocation}/{@code currentTargets} son lo que un componente deja
 * para que el siguiente lo use (ej. PROJECTILE deja el punto de colisión y
 * las entidades golpeadas, que DAMAGE_DIRECT/HEAL/APPLY_EFFECT/PUSH/PULL
 * leen después).
 * <p>
 * Los campos {@code extraProjectiles}/{@code piercing}/{@code
 * explosiveRadius}/{@code extraEffectId} los rellena {@code
 * RuneModifierApplier} antes de ejecutar el pipeline — nunca se leen desde
 * el YAML del hechizo en sí.
 */
public final class SpellCastContext {

    private final LivingEntity caster;
    private final CreatureCast creature;
    private final Vector aimed;
    private final Spell spell;
    private final MagicSchool school;
    private final SpellCatalyst catalyst;
    private final double powerMultiplier;
    private final double rangeMultiplier;

    private Location currentLocation;
    private List<LivingEntity> currentTargets = new ArrayList<>();
    private final Set<UUID> alreadyHit = new HashSet<>();

    private int extraProjectiles;
    private boolean piercing;
    private int maxPierces = 1;
    private double explosiveRadius;
    private double explosiveDamage;
    private boolean explosiveConsumed;
    private String extraEffectId;
    private boolean launched;

    public SpellCastContext(Player caster, Spell spell, MagicSchool school, SpellCatalyst catalyst,
            double powerMultiplier, double rangeMultiplier) {
        this(caster, null, spell, school, catalyst, powerMultiplier, rangeMultiplier);
    }

    /** De una criatura: sin catalizador, y con la potencia que pida. */
    public SpellCastContext(CreatureCast creature, Spell spell, MagicSchool school) {
        this(creature.caster(), creature, spell, school, null, creature.power(), 1);
    }

    private SpellCastContext(LivingEntity caster, CreatureCast creature, Spell spell, MagicSchool school,
            SpellCatalyst catalyst, double powerMultiplier, double rangeMultiplier) {
        this.caster = caster;
        this.creature = creature;
        this.aimed = creature == null ? null : aim(creature);
        this.spell = spell;
        this.school = school;
        this.catalyst = catalyst;
        this.powerMultiplier = powerMultiplier;
        this.rangeMultiplier = rangeMultiplier;
        this.currentLocation = origin();
    }

    private static Vector aim(CreatureCast cast) {
        Location eyes = cast.caster().getEyeLocation();
        Vector to = cast.aim().toVector().subtract(eyes.toVector());
        return to.lengthSquared() < 1e-4 ? eyes.getDirection() : to.normalize();
    }

    /** Copia superficial para EXTRA_PROJECTILES — cada proyectil extra corre el resto del pipeline de forma independiente. */
    public SpellCastContext copyForExtraProjectile() {

        SpellCastContext copy = new SpellCastContext(caster, creature, spell, school, catalyst, powerMultiplier,
                rangeMultiplier);
        copy.currentLocation = currentLocation.clone();
        copy.piercing = piercing;
        copy.maxPierces = maxPierces;
        copy.explosiveRadius = explosiveRadius;
        copy.explosiveDamage = explosiveDamage;
        copy.extraEffectId = extraEffectId;
        // extraProjectiles se deja en 0 en la copia — si no, cada clon volvería a clonarse infinitamente.
        return copy;
    }

    public LivingEntity caster() {
        return caster;
    }

    /** El lanzador, o {@code null} si es una criatura: ella no toca bloques, ni comandos, ni invoca. */
    public Player player() {
        return creature == null ? (Player) caster : null;
    }

    /** De dónde sale: los ojos de quien lanza, o el punto marcado. */
    public Location origin() {
        return creature != null && creature.fromAim() ? creature.aim().clone() : caster.getEyeLocation();
    }

    /** Hacia dónde: la mirada del jugador en este instante, o el punto al que apuntó la criatura. */
    public Vector direction() {
        return creature != null ? aimed.clone() : caster.getEyeLocation().getDirection().normalize();
    }

    /** Un jugador alcanza a todos menos a sí mismo; una criatura, solo a quien le permitan. */
    public boolean reaches(LivingEntity entity) {
        return creature == null ? !entity.equals(caster)
                : entity instanceof Player player && creature.victims().test(player);
    }

    /** El daño de un hechizo, con la resistencia mágica de quien lo recibe (como mucho le quita un 80 %). */
    public void hurt(LivingEntity target, double amount) {
        if (target instanceof Player player) {
            amount *= 1 - Math.min(80, Stats.bonus(player, Stats.MAGIC_RESISTANCE)) / 100;
            if (creature != null) {
                creature.damage().accept(player, amount);
                return;
            }
        }
        target.damage(amount, caster);
    }

    /** El hechizo de una criatura muere con ella. */
    public boolean alive() {
        return creature == null || caster.isValid() && !caster.isDead();
    }

    /** Ya salió un proyectil: si no dio a nadie, una criatura no acierta después con la mirada. */
    public void markLaunched() {
        this.launched = true;
    }

    public boolean missed() {
        return creature != null && launched;
    }

    public Spell spell() {
        return spell;
    }

    public MagicSchool school() {
        return school;
    }

    public SpellCatalyst catalyst() {
        return catalyst;
    }

    public double powerMultiplier() {
        return powerMultiplier;
    }

    public double rangeMultiplier() {
        return rangeMultiplier;
    }

    public Location currentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(Location location) {
        this.currentLocation = location;
    }

    public List<LivingEntity> currentTargets() {
        return currentTargets;
    }

    public void setCurrentTargets(List<LivingEntity> targets) {
        this.currentTargets = targets;
    }

    public Set<UUID> alreadyHit() {
        return alreadyHit;
    }

    public int extraProjectiles() {
        return extraProjectiles;
    }

    public void setExtraProjectiles(int extraProjectiles) {
        this.extraProjectiles = Math.max(0, extraProjectiles);
    }

    public boolean piercing() {
        return piercing;
    }

    public int maxPierces() {
        return maxPierces;
    }

    public void setPiercing(int maxPierces) {
        this.piercing = true;
        this.maxPierces = Math.max(1, maxPierces);
    }

    public double explosiveRadius() {
        return explosiveRadius;
    }

    public double explosiveDamage() {
        return explosiveDamage;
    }

    public void setExplosive(double radius, double damage) {
        this.explosiveRadius = radius;
        this.explosiveDamage = damage;
    }

    public String extraEffectId() {
        return extraEffectId;
    }

    public void setExtraEffectId(String extraEffectId) {
        this.extraEffectId = extraEffectId;
    }

    public boolean explosiveConsumed() {
        return explosiveConsumed;
    }

    public void markExplosiveConsumed() {
        this.explosiveConsumed = true;
    }

}
