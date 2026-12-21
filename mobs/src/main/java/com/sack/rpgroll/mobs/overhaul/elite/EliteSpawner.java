package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.rarity.MobRarities;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Le da modificadores a lo que acaba de salir con rareza, según {@code elites/_rules.yml}. Se registra después de
 * {@link MobRarities} y de la dificultad, para contar toda la vida que ya tiene.
 */
public final class EliteSpawner implements Listener {

    /** Familia única en los topes: {@code per-world} cuenta todas juntas. */
    static final String FAMILY = "elite";

    private final BooleanSupplier enabled;
    private final Supplier<EliteRules> rules;
    private final MobRarities rarities;
    private final EliteManager elites;
    private final EliteApplier applier;
    private final SpawnCaps caps;
    private final Predicate<LivingEntity> modeled;
    private final DoubleSupplier random;

    /** @param modeled si es una variante con modelo 3D */
    public EliteSpawner(BooleanSupplier enabled, Supplier<EliteRules> rules, MobRarities rarities, EliteManager elites,
            EliteApplier applier, SpawnCaps caps, Predicate<LivingEntity> modeled, DoubleSupplier random) {
        this.enabled = enabled;
        this.rules = rules;
        this.rarities = rarities;
        this.elites = elites;
        this.applier = applier;
        this.caps = caps;
        this.modeled = modeled;
        this.random = random;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {

        LivingEntity entity = event.getEntity();
        MobRarities.Tier rarity = enabled.getAsBoolean() ? rarities.tierOf(entity) : null;
        EliteRules.Tier tier = rarity == null ? null : rules.get().tiers().get(rarity.id());
        if (tier == null || random.getAsDouble() * 100 >= tier.chance() || !applier.ids(entity).isEmpty()) {
            return;
        }

        Location at = event.getLocation();
        if (!caps.allows(VariantGroup.ELITE, VariantRuntime.chunkKey(at), at.getWorld().getName(), FAMILY,
                VariantRuntime.nearestPlayer(at))) {
            return;
        }

        String type = entity.getType().name();
        boolean model = modeled.test(entity);
        List<EliteDefinition> pool = elites.getAll().stream().filter(elite -> elite.allows(type, model)).toList();
        int count = tier.min() + (int) (random.getAsDouble() * (tier.max() - tier.min() + 1));
        List<EliteDefinition> chosen = ElitePicker.pick(pool, count, rules.get().forbidden(),
                list -> applier.fits(entity, list, rules.get().limits()), random);

        // EliteRuntime la cuenta al entrar al mundo: aquí otro plugin aún puede cancelarla.
        if (!chosen.isEmpty()) {
            applier.apply(entity, chosen);
        }
    }

}
