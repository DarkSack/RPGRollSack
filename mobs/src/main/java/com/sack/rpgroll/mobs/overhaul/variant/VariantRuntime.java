package com.sack.rpgroll.mobs.overhaul.variant;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Mantiene las variantes vivas: al entrar una criatura al mundo (aparición,
 * carga de chunk, reinicio) relee su id del PDC, vuelve a poner el modelo y
 * la cuenta en los topes; si su variante ya no existe tras un reload, la deja
 * vanilla. Al salir, libera su hueco.
 */
public final class VariantRuntime implements Listener {

    private final VariantManager variants;
    private final VariantApplier applier;
    private final SpawnCaps caps;
    private final Set<UUID> loaded = new HashSet<>();

    public VariantRuntime(VariantManager variants, VariantApplier applier, SpawnCaps caps) {
        this.variants = variants;
        this.applier = applier;
        this.caps = caps;
    }

    public Optional<VariantDefinition> variantOf(LivingEntity entity) {
        return applier.variantId(entity).flatMap(variants::get);
    }

    /** UUID de las variantes cargadas ahora mismo (solo lectura). */
    public Set<UUID> loaded() {
        return Collections.unmodifiableSet(loaded);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof LivingEntity entity) {
            track(entity);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        UUID id = event.getEntity().getUniqueId();
        if (loaded.remove(id)) {
            caps.remove(id);
        }
    }

    /** Registra (o retira, si su variante desapareció) una criatura con PDC de variante. */
    public void track(LivingEntity entity) {

        Optional<String> id = applier.variantId(entity);
        if (id.isEmpty()) {
            return;
        }

        Optional<VariantDefinition> variant = variants.get(id.get());
        if (variant.isEmpty()) {
            applier.strip(entity);
            loaded.remove(entity.getUniqueId());
            caps.remove(entity.getUniqueId());
            return;
        }

        applier.attachVisuals(entity, variant.get());
        loaded.add(entity.getUniqueId());

        Location at = entity.getLocation();
        caps.add(entity.getUniqueId(), chunkKey(at), at.getWorld().getName(), variant.get().family(),
                nearestPlayer(at));
    }

    /** Tras {@code /mobadmin reload}: revisa todas las variantes cargadas contra el contenido nuevo. */
    public void rescan() {
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                track(entity);
            }
        }
    }

    public static long chunkKey(Location location) {
        long x = location.getBlockX() >> 4;
        long z = location.getBlockZ() >> 4;
        return (x & 0xffffffffL) | ((z & 0xffffffffL) << 32);
    }

    /** El jugador al que se le cuenta una variante, esté a la distancia que esté; {@code null} si no hay. */
    public static UUID nearestPlayer(Location at) {

        UUID best = null;
        double bestDistance = Double.MAX_VALUE;

        for (Player player : at.getWorld().getPlayers()) {
            double d = player.getLocation().distanceSquared(at);
            if (d < bestDistance) {
                bestDistance = d;
                best = player.getUniqueId();
            }
        }

        return best;
    }

}
