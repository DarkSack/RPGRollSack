package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.common.event.magic.SpellCastEvent;
import com.sack.rpgroll.common.integration.SoftDepend;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.magic.affinity.AffinityResolver;
import com.sack.rpgroll.magic.api.CreatureCast;
import com.sack.rpgroll.magic.core.MagicSchool;
import com.sack.rpgroll.magic.core.Rune;
import com.sack.rpgroll.magic.core.RuneManager;
import com.sack.rpgroll.magic.core.SchoolManager;
import com.sack.rpgroll.magic.core.Spell;
import com.sack.rpgroll.magic.core.SpellCatalyst;
import com.sack.rpgroll.magic.core.SpellComponent;
import com.sack.rpgroll.magic.runtime.PlayerSpellbook;
import com.sack.rpgroll.fx.api.RPGRollFXAPI;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Orquesta un cast completo: chequea/descuenta costo, chequea/inicia
 * cooldown, resuelve las runas adjuntas, arma el {@link SpellCastContext} y
 * corre el pipeline de componentes en secuencia — pausando en PROJECTILE
 * (colisión sobre varios ticks) y DELAY (espera), todo lo demás corre
 * sincrónico dentro del mismo tick.
 */
public class SpellCastEngine {

    private final Plugin plugin;
    private final SchoolManager schoolManager;
    private final RuneManager runeManager;
    private final SpellComponentExecutor executor;
    private final LangManager lang;
    private final Consumer<Event> events;

    public SpellCastEngine(Plugin plugin, SchoolManager schoolManager, RuneManager runeManager, LangManager lang) {
        this(plugin, schoolManager, runeManager, lang, event -> Bukkit.getPluginManager().callEvent(event));
    }

    /** {@code events} recibe los eventos que lanza el motor; los tests lo sustituyen por un recolector. */
    public SpellCastEngine(Plugin plugin, SchoolManager schoolManager, RuneManager runeManager, LangManager lang,
            Consumer<Event> events) {
        this.events = events;
        this.plugin = plugin;
        this.schoolManager = schoolManager;
        this.runeManager = runeManager;
        this.executor = new SpellComponentExecutor(plugin);
        this.lang = lang;
    }

    public LangManager lang() {
        return lang;
    }

    public CastResult cast(Spell spell, Player caster, PlayerSpellbook spellbook, SpellCatalyst catalyst) {

        Optional<MagicSchool> schoolOpt = schoolManager.get(spell.schoolId());

        if (schoolOpt.isEmpty()) {
            return CastResult.failure(lang.raw("cast.reason.school_missing", "school", spell.schoolId()));
        }

        MagicSchool school = schoolOpt.get();

        List<Rune> runes = spellbook.runesFor(spell.id()).stream()
                .map(runeManager::get)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();

        var costCooldownMods = RuneModifierApplier.resolveCostCooldown(runes);

        long now = System.currentTimeMillis();

        if (spellbook.isOnCooldown(spell.id(), now)) {
            double secondsLeft = spellbook.remainingCooldownMillis(spell.id(), now) / 1000.0;
            return CastResult.failure(lang.raw("cast.reason.on_cooldown", "seconds",
                    String.format(Locale.ROOT, "%.1f", secondsLeft)));
        }

        double costMultiplier = (catalyst != null ? catalyst.costMultiplier() : 1.0) * costCooldownMods.costMultiplier();
        List<String> reasons = SpellCostChecker.checkOnly(caster, spell.cost(), costMultiplier, lang);

        if (!reasons.isEmpty()) {
            return CastResult.failure(reasons);
        }

        SpellCostChecker.deduct(caster, spell.cost(), costMultiplier);

        long cooldownMillis = (long) (spell.cooldownTicks() * 50L * costCooldownMods.cooldownMultiplier());
        spellbook.startCooldown(spell.id(), Math.max(0, cooldownMillis), now);

        events.accept(new SpellCastEvent(caster, spell.id(), spell.schoolId(), spell.tags()));

        double affinityMultiplier = AffinityResolver.multiplierFor(caster, school);
        double powerMultiplier = affinityMultiplier * (catalyst != null ? catalyst.powerMultiplier() : 1.0)
                * (1 + com.sack.rpgroll.common.stat.Stats.bonus(caster, com.sack.rpgroll.common.stat.Stats.MAGIC_POWER) / 100);
        double rangeMultiplier = catalyst != null ? catalyst.rangeMultiplier() : 1.0;

        SpellCastContext context = new SpellCastContext(caster, spell, school, catalyst, powerMultiplier,
                rangeMultiplier);

        RuneModifierApplier.applyToContext(context, runes);

        playCastFeedback(school, context);

        runFrom(context, spell.components(), 0);

        return CastResult.ok();
    }

    /** Lo lanza una criatura: sin coste, espera, runas, afinidad ni evento. Lo que puede hacer está en {@link CreatureCast}. */
    public CastResult castAs(Spell spell, CreatureCast cast) {

        MagicSchool school = schoolManager.get(spell.schoolId()).orElse(null);
        if (school == null) {
            return CastResult.failure(lang.raw("cast.reason.school_missing", "school", spell.schoolId()));
        }
        SpellCastContext context = new SpellCastContext(cast, spell, school);
        playCastFeedback(school, context);
        runFrom(context, spell.components(), 0);
        return CastResult.ok();
    }

    private void playCastFeedback(MagicSchool school, SpellCastContext context) {

        LivingEntity caster = context.caster();

        if (school.castSoundOnCast() != null) {
            try {
                Sound sound = Sound.valueOf(school.castSoundOnCast().trim().toUpperCase(Locale.ROOT));
                caster.getWorld().playSound(caster.getLocation(), sound, 1.0f, 1.0f);
            } catch (IllegalArgumentException ignored) {
            }
        }

        if (school.castEffectId() != null && (SoftDepend.enabled("RPGRoll-FX") && RPGRollFXAPI.isReady())) {
            if (context.player() == null) {
                CreatureVisuals.play(school.castEffectId(), context, caster.getLocation());
            } else {
                RPGRollFXAPI.get().play(school.castEffectId(), context.player());
            }
        }
    }

    private void runFrom(SpellCastContext context, List<SpellComponent> components, int index) {

        if (index >= components.size() || !context.alive()) {
            return;
        }

        SpellComponent component = components.get(index);

        switch (component.type()) {

            case PROJECTILE -> executeProjectile(component, context, components, index);

            case DELAY -> {
                int ticks = Math.max(1, component.paramInt("ticks", 20));
                Bukkit.getScheduler().runTaskLater(plugin, () -> runFrom(context, components, index + 1), ticks);
            }

            default -> {
                executor.execute(component, context);
                runFrom(context, components, index + 1);
            }
        }
    }

    private void executeProjectile(SpellComponent component, SpellCastContext context, List<SpellComponent> components,
            int index) {

        int extras = context.extraProjectiles();
        double spreadDegrees = component.paramDouble("spread-degrees", 15);

        launchProjectile(component, context, 0, components, index);

        for (int i = 1; i <= extras; i++) {

            SpellCastContext clone = context.copyForExtraProjectile();
            double sign = (i % 2 == 0) ? -1 : 1;
            double angle = spreadDegrees * Math.ceil(i / 2.0) * sign;

            launchProjectile(component, clone, angle, components, index);
        }
    }

    private void launchProjectile(SpellComponent component, SpellCastContext context, double yawOffsetDegrees,
            List<SpellComponent> components, int index) {

        Location origin = context.origin();
        World world = origin.getWorld();
        Vector direction = yawOffsetDegrees == 0 ? context.direction()
                : rotateAroundY(context.direction(), yawOffsetDegrees);
        context.markLaunched();
        int pierce = component.paramInt("pierce", 1);
        if (pierce > context.maxPierces()) {
            context.setPiercing(pierce);
        }

        double speed = Math.max(0.1, component.paramDouble("speed", 0.8));
        double maxDistance = component.paramDouble("max-distance", 20) * context.rangeMultiplier();
        double hitRadius = component.paramDouble("hit-radius", 1.0);
        Particle trailParticle = parseParticle(component.param("trail-particle", "ENCHANTED_HIT"));

        // La estela era literalmente una partícula por tick, sin dispersión:
        // por eso un proyectil se veía como un hilo y no como una estela.
        int trailCount = Math.max(1, component.paramInt("trail-count", 1));
        double trailOffset = component.paramDouble("trail-offset", 0);
        double trailSpeed = component.paramDouble("trail-speed", 0);
        double trailDensity = Math.max(0.1, component.paramDouble("trail-density", 1.0));
        int perTick = Math.max(1, (int) Math.round(trailCount * trailDensity));

        // Un efecto completo de RPGRoll-FX disparado cada N ticks del
        // vuelo: es lo que convierte una flecha en una onda sónica.
        String trailEffectId = component.param("trail-effect", null);
        int trailEffectInterval = Math.max(1, component.paramInt("trail-effect-interval", 4));
        String impactEffectId = component.param("impact-effect", null);

        int maxTicks = (int) Math.ceil(maxDistance / speed) + 5;

        context.setCurrentLocation(origin.clone());

        new BukkitRunnable() {

            int traveled = 0;
            final Location current = origin.clone();

            /**
             * El efecto de impacto tiene que dispararse en las TRES salidas del
             * proyectil: bloque sólido, entidad golpeada y distancia agotada.
             * Antes solo saltaba contra un bloque, así que pegarle a un mob —el
             * caso más común— no mostraba nada.
             */
            void playImpact(Location where) {
                if (impactEffectId != null) {
                    playEffect(impactEffectId, context, where.clone());
                }
            }

            @Override
            public void run() {

                if (!context.alive()) {
                    cancel();
                    return;
                }

                if (traveled >= maxTicks) {
                    playImpact(current);
                    cancel();
                    runFrom(context, components, index + 1);
                    return;
                }

                current.add(direction.clone().multiply(speed));
                context.setCurrentLocation(current.clone());

                world.spawnParticle(trailParticle, current, perTick,
                        trailOffset, trailOffset, trailOffset, trailSpeed);

                if (trailEffectId != null && traveled % trailEffectInterval == 0) {
                    playEffect(trailEffectId, context, current.clone());
                }

                if (current.getBlock().getType().isSolid()) {
                    playImpact(current);
                    cancel();
                    runFrom(context, components, index + 1);
                    return;
                }

                for (Entity entity : world.getNearbyEntities(current, hitRadius, hitRadius, hitRadius)) {

                    if (!(entity instanceof LivingEntity living) || !context.reaches(living)
                            || context.alreadyHit().contains(entity.getUniqueId())) {
                        continue;
                    }

                    context.alreadyHit().add(entity.getUniqueId());

                    List<LivingEntity> targets = new ArrayList<>(context.currentTargets());
                    targets.add(living);
                    context.setCurrentTargets(targets);

                    if (!context.piercing() || targets.size() >= context.maxPierces()) {
                        playImpact(living.getLocation().add(0, living.getHeight() / 2.0, 0));
                        cancel();
                        runFrom(context, components, index + 1);
                        return;
                    }
                }

                traveled++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static void playEffect(String effectId, SpellCastContext context, Location at) {
        if (context.player() == null) {
            CreatureVisuals.play(effectId, context, at);
        } else {
            com.sack.rpgroll.common.integration.ParticlesIntegration.play(effectId, context.player(), at);
        }
    }

    private Vector rotateAroundY(Vector vector, double degrees) {

        double radians = Math.toRadians(degrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        double x = vector.getX() * cos + vector.getZ() * sin;
        double z = -vector.getX() * sin + vector.getZ() * cos;

        return new Vector(x, vector.getY(), z).normalize();
    }

    private Particle parseParticle(String raw) {
        try {
            return Particle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Particle.ENCHANTED_HIT;
        }
    }

}
