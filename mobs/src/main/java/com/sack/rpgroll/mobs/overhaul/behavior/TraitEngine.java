package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reparte lo que pasa a los rasgos de cada variante, vengan de {@code traits/*.yml} o de otro
 * plugin, y lleva dos ajustes de explosión que van en {@code stats}: {@code explosion_radius}
 * (multiplicador, hasta {@code max-explosion-radius} de {@code performance.yml}) y {@code block_damage: 0}
 * (no rompe bloques).
 */
public class TraitEngine implements TraitReactions, Listener {

    private final VariantRuntime runtime;
    private final MobContextTags contextTags;
    private final TraitManager yaml;
    private final Map<String, TraitReactions> code = new HashMap<>();
    private final Map<String, List<TraitReactions>> cache = new HashMap<>();
    private final Map<String, Optional<HideSettings>> hides = new HashMap<>();
    private final Map<String, Set<Forbid>> forbidden = new HashMap<>();
    private final Hiding hiding;
    private double maxExplosionRadius = PerformanceSettings.DEFAULTS.maxExplosionRadius();

    public TraitEngine(VariantRuntime runtime, MobContextTags contextTags, TraitManager yaml) {
        this.runtime = runtime;
        this.contextTags = contextTags;
        this.yaml = yaml;
        this.hiding = new Hiding(runtime, this::hide, System::currentTimeMillis);
    }

    /** Quién está escondido y cuándo sale. */
    public Hiding hiding() {
        return hiding;
    }

    /** Tope de {@code explosion_radius} ({@code performance.yml}). */
    public void maxExplosionRadius(double multiplier) {
        this.maxExplosionRadius = multiplier;
    }

    /** Rasgo en código; si hay un archivo con el mismo id, manda el código. */
    public void register(String id, TraitReactions trait) {
        code.put(id.trim().toLowerCase(Locale.ROOT), trait);
        clearCache();
    }

    /** Ids que una variante puede citar, en minúsculas. */
    public Set<String> ids() {
        Set<String> ids = new HashSet<>(code.keySet());
        yaml.getAll().forEach(trait -> ids.add(trait.id()));
        return ids;
    }

    /** Los de {@code traits/*.yml}. */
    public Collection<TraitDefinition> definitions() {
        return yaml.getAll();
    }

    public void reload() {
        yaml.reload();
        clearCache();
    }

    /** Tras un reload: los rasgos se vuelven a leer de las variantes nuevas. */
    public void clearCache() {
        cache.clear();
        hides.clear();
        forbidden.clear();
        hiding.clearCache();
    }

    /** Cómo se esconde: lo del primer rasgo con {@code hide}, con las claves que cambie la variante; o {@code null}. */
    public HideSettings hide(VariantDefinition variant) {
        return hides.computeIfAbsent(variant.id(), id -> {
            HideSettings base = files(variant).map(TraitDefinition::hide).filter(Objects::nonNull).findFirst()
                    .orElse(null);
            ConfigurationSection own = variant.rules().hide();
            return Optional.ofNullable(own == null ? base
                    : HideSettings.from(own, base == null ? HideSettings.LEGACY : base, "variante '" + id + "'"));
        }).orElse(null);
    }

    /** Lo que prohíben sus rasgos y ella misma, menos lo que permite. */
    public Set<Forbid> forbidden(VariantDefinition variant) {
        return forbidden.computeIfAbsent(variant.id(), id -> {
            Set<Forbid> result = EnumSet.noneOf(Forbid.class);
            files(variant).forEach(trait -> result.addAll(trait.forbid()));
            result.addAll(variant.rules().forbid());
            result.removeAll(variant.rules().allow());
            return result;
        });
    }

    private Stream<TraitDefinition> files(VariantDefinition variant) {
        return variant.traits().stream().map(raw -> raw.trim().toLowerCase(Locale.ROOT))
                .filter(id -> !code.containsKey(id)).map(yaml::get).flatMap(Optional::stream);
    }

    /** Los desconocidos se ignoran (el validador avisa). */
    private List<TraitReactions> traitsOf(VariantDefinition variant) {
        List<TraitReactions> known = cache.get(variant.id());
        if (known == null) {
            known = new ArrayList<>();
            for (String raw : variant.traits()) {
                String id = raw.trim().toLowerCase(Locale.ROOT);
                if (code.containsKey(id)) {
                    known.add(code.get(id));
                } else {
                    yaml.get(id).map(trait -> new YamlTrait(trait, contextTags)).ifPresent(known::add);
                }
            }
            cache.put(variant.id(), known);
        }
        return known;
    }

    public boolean periodic(VariantDefinition variant) {
        return hide(variant) != null || traitsOf(variant).stream().anyMatch(TraitReactions::periodic);
    }

    @Override
    public void onApply(LivingEntity entity, VariantDefinition variant) {
        if (variant.rules().sounds() != null) {
            YamlTrait.silence(entity);
        }
        traitsOf(variant).forEach(trait -> trait.onApply(entity, variant));
    }

    /** Al volver a vanilla: fuera los efectos permanentes de los rasgos y el silencio que pusimos nosotros. */
    public void onStrip(LivingEntity entity) {

        hiding.recover(entity);
        clearPermanentEffects(entity);
        if (entity.getPersistentDataContainer().has(YamlTrait.SILENCED)) {
            entity.setSilent(false);
            entity.getPersistentDataContainer().remove(YamlTrait.SILENCED);
        }
    }

    /** Solo los que pone un rasgo: infinitos, de ambiente y sin partículas. */
    private static void clearPermanentEffects(LivingEntity entity) {
        for (PotionEffect active : List.copyOf(entity.getActivePotionEffects())) {
            if (active.isInfinite() && active.isAmbient() && !active.hasParticles()) {
                entity.removePotionEffect(active.getType());
            }
        }
    }

    @Override
    public void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {
        for (TraitReactions trait : traitsOf(variant)) {
            trait.onDamaged(victim, variant, event);
            if (event.isCancelled()) {
                return;
            }
        }
    }

    @Override
    public void onExplode(LivingEntity entity, VariantDefinition variant, EntityExplodeEvent event) {
        traitsOf(variant).forEach(trait -> trait.onExplode(entity, variant, event));
    }

    @Override
    public void onTick(LivingEntity entity, VariantDefinition variant) {
        hiding.tick(entity, variant);
        for (TraitReactions trait : traitsOf(variant)) {
            if (trait.periodic()) {
                trait.onTick(entity, variant);
            }
        }
    }

    @Override
    public String animation(LivingEntity entity, VariantDefinition variant) {
        String hide = hiding.animation(entity, variant);
        return hide != null ? hide : traitsOf(variant).stream().map(trait -> trait.animation(entity, variant))
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    // ============ Explosiones ============

    /** {@code block_damage: 0}: sin bloques rotos. En LOW, antes de protecciones y registros, nunca en MONITOR. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onExplodeBlocks(EntityExplodeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        runtime.variantOf(entity).ifPresent(variant -> {
            if (variant.breaksNoBlocks()) {
                event.blockList().clear();
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        runtime.variantOf(entity).ifPresent(variant -> {
            Double radius = variant.stats().get("explosion_radius");
            if (radius != null && radius > 0) {
                event.setRadius(event.getRadius() * (float) Math.min(maxExplosionRadius, radius));
            }
        });
    }

    /**
     * La nube que la vanilla deja al explotar un creeper reparte los efectos
     * que lleva puestos: los de un rasgo y la invisibilidad que esconde al mob
     * bajo su modelo son infinitos, y el jugador se los quedaría para siempre.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrimed(ExplosionPrimeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        ModelsIntegration.reveal(entity);
        if (runtime.variantOf(entity).isPresent()) {
            clearPermanentEffects(entity);
        }
    }

}
