package com.sack.rpgroll.mobs.overhaul.elite;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.overhaul.action.Minions;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantHooks;
import com.sack.rpgroll.mobs.overhaul.loot.LootTable;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Premio de élite: una tirada de su tabla por modificador, si la mató un jugador y no la mató casi toda una caída, la
 * lava o cualquier otra cosa: una granja no lo cobra.
 */
public final class EliteLoot implements Listener {

    /** {@link VariantHooks#grant}. */
    public interface Grant {
        void grant(EntityDeathEvent event, LootTable table, Player killer);
    }

    private final EliteRuntime elites;
    private final Supplier<EliteRules> rules;
    private final LootTableManager tables;
    private final Grant grant;
    /** Vida que le quitó algo que no era un jugador. */
    private final Map<UUID, Double> foreign = new HashMap<>();

    public EliteLoot(EliteRuntime elites, Supplier<EliteRules> rules, LootTableManager tables, Grant grant) {
        this.elites = elites;
        this.rules = rules;
        this.tables = tables;
        this.grant = grant;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof LivingEntity entity && !elites.of(entity).isEmpty() && !byPlayer(event)) {
            foreign.merge(entity.getUniqueId(), Math.min(event.getFinalDamage(), entity.getHealth()), Double::sum);
        }
    }

    private static boolean byPlayer(EntityDamageEvent event) {
        LivingEntity attacker = event instanceof EntityDamageByEntityEvent hit
                ? VariantHooks.attacker(hit.getDamager()) : null;
        return attacker instanceof Player || attacker instanceof Tameable pet && pet.isTamed();
    }

    /** Lo último: ni la rareza ni la dificultad multiplican el premio. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {

        LivingEntity entity = event.getEntity();
        List<EliteDefinition> own = elites.of(entity);
        Player killer = entity.getKiller();
        SpawnReason origin = entity.getEntitySpawnReason();
        if (own.isEmpty() || killer == null || Minions.is(entity) || origin == SpawnReason.SPAWNER
                || origin == SpawnReason.TRIAL_SPAWNER) {
            return;
        }

        AttributeInstance health = VariantApplier.instance(entity, "max_health");
        if (health != null && foreign.getOrDefault(entity.getUniqueId(), 0.0) * 2 >= health.getValue()) {
            return;
        }
        tables.get(rules.get().lootTable()).ifPresent(table -> own.forEach(elite -> grant.grant(event, table, killer)));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        foreign.remove(event.getEntity().getUniqueId());
    }

}
