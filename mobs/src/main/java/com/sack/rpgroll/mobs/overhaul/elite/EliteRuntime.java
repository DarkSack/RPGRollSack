package com.sack.rpgroll.mobs.overhaul.elite;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Las élites cargadas. Al entrar una al mundo la apunta sin volver a ponerle nada: sus atributos se guardan con ella.
 * Si están apagadas, o un archivo ya no existe, le quita lo que sobra.
 */
public final class EliteRuntime implements Listener {

    private final EliteManager elites;
    private final EliteApplier applier;
    private final SpawnCaps caps;
    private final BooleanSupplier enabled;
    private final Map<UUID, List<EliteDefinition>> loaded = new HashMap<>();
    private java.util.function.Consumer<LivingEntity> changed = entity -> {
    };

    /** @param caps aparte de los de las variantes: una criatura puede ser las dos cosas */
    public EliteRuntime(EliteManager elites, EliteApplier applier, SpawnCaps caps, BooleanSupplier enabled) {
        this.elites = elites;
        this.applier = applier;
        this.caps = caps;
        this.enabled = enabled;
    }

    /** ¿Está encendido {@code overhaul.elites}? */
    public boolean enabled() {
        return enabled.getAsBoolean();
    }

    /** Avisa cuando un comando le cambia los modificadores. */
    public void onChange(java.util.function.Consumer<LivingEntity> hook) {
        changed = hook;
    }

    /** Estos y no los que llevara; vacía, ninguno. Sin sorteo ni topes: es para el comando. */
    public void set(LivingEntity entity, List<EliteDefinition> chosen) {
        applier.strip(entity);
        if (!chosen.isEmpty()) {
            applier.apply(entity, chosen);
        }
        track(entity);
        changed.accept(entity);
    }

    /** UUID de las élites cargadas (solo lectura). */
    public Set<UUID> loaded() {
        return Collections.unmodifiableSet(loaded.keySet());
    }

    /** Sus modificadores; vacía si no es élite. */
    public List<EliteDefinition> of(LivingEntity entity) {
        return loaded.getOrDefault(entity.getUniqueId(), List.of());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof LivingEntity entity) {
            track(entity);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        forget(event.getEntity().getUniqueId());
    }

    private void forget(UUID id) {
        if (loaded.remove(id) != null) {
            caps.remove(id);
        }
    }

    /** Sigue contando en el chunk donde está. */
    void moved(LivingEntity entity) {
        caps.moveChunk(entity.getUniqueId(), VariantRuntime.chunkKey(entity.getLocation()));
    }

    /** La apunta si lleva modificadores; con alguno que ya no vale, la limpia y le vuelve a poner los demás. */
    public void track(LivingEntity entity) {

        List<String> ids = applier.ids(entity);
        List<EliteDefinition> known = enabled.getAsBoolean()
                ? ids.stream().map(elites::get).flatMap(Optional::stream).toList() : List.of();

        if (known.size() < ids.size()) {
            double health = entity.getHealth();
            applier.strip(entity);
            if (!known.isEmpty()) {
                applier.apply(entity, known);
                entity.setHealth(Math.min(health, entity.getHealth()));
            }
        }
        if (known.isEmpty()) {
            forget(entity.getUniqueId());
            return;
        }

        loaded.put(entity.getUniqueId(), known);
        Location at = entity.getLocation();
        caps.add(entity.getUniqueId(), VariantGroup.ELITE, VariantRuntime.chunkKey(at), at.getWorld().getName(),
                EliteSpawner.FAMILY, VariantRuntime.nearestPlayer(at));
    }

    /** Tras arrancar o recargar, después de {@link VariantRuntime#rescan()}: quitar una variante se lleva los efectos. */
    public void rescan() {
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                track(entity);
                applier.applyTraits(entity, of(entity));
            }
        }
    }

}
