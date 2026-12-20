package com.sack.rpgroll.mobs.overhaul.variant;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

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
    /** Con el modelo puesto, y de qué grupo es. */
    private final Map<UUID, VariantGroup> modeled = new HashMap<>();
    private BooleanSupplier protectRanching = () -> true;
    private BooleanSupplier originals = () -> true;
    private Consumer<LivingEntity> trackHook = entity -> {
    };
    private BiConsumer<LivingEntity, Boolean> modelHook = (entity, modeled) -> {
    };

    public VariantRuntime(VariantManager variants, VariantApplier applier, SpawnCaps caps) {
        this.variants = variants;
        this.applier = applier;
        this.caps = caps;
    }

    /** {@code protect-ranching} de vanilla-entities.yml. */
    public void protectRanching(BooleanSupplier protectRanching) {
        this.protectRanching = protectRanching;
    }

    /** {@code overhaul.originals}: con él apagado, las que no son de nadie se van al recargar. */
    public void originals(BooleanSupplier originals) {
        this.originals = originals;
    }

    /** Se llama al ponerle ({@code true}) o quitarle el modelo a una variante. */
    public void modelHook(BiConsumer<LivingEntity, Boolean> hook) {
        this.modelHook = hook;
    }

    private void modeled(LivingEntity entity, boolean now, VariantGroup group) {
        UUID id = entity.getUniqueId();
        if (now ? modeled.put(id, group) == null : modeled.remove(id) != null) {
            modelHook.accept(entity, now);
        }
    }

    /** Se llama con cada criatura con variante que entra al mundo o se revisa tras un reload. */
    public void trackHook(Consumer<LivingEntity> hook) {
        this.trackHook = hook;
    }

    public Optional<VariantDefinition> variantOf(LivingEntity entity) {
        return applier.variantId(entity).flatMap(variants::get);
    }

    /** UUID de las variantes cargadas ahora mismo (solo lectura). */
    public Set<UUID> loaded() {
        return Collections.unmodifiableSet(loaded);
    }

    /** UUID de las variantes con el modelo puesto (solo lectura). */
    public Set<UUID> modeled() {
        return Collections.unmodifiableSet(modeled.keySet());
    }

    /**
     * Pone el modelo de la variante si hay un jugador a {@code active-radius} y ninguno tiene ya
     * {@code max-modeled-near-player} alrededor (los animales tienen el suyo). Si no, se ve la criatura
     * vanilla con su partícula de respaldo, y el ticker lo vuelve a intentar (también si FMM aún estaba arrancando).
     * Las originales lo llevan siempre: las limita cuántas nacen.
     */
    public void attachModel(LivingEntity entity, VariantDefinition variant) {

        UUID id = entity.getUniqueId();
        String model = variant.model().modelEngineId();

        if (variant.original() && !ModelsIntegration.canShow(model)) {
            if (Originals.leaves(entity)) {
                entity.remove();
            } else if (ModelsIntegration.isAvailable()) {
                ModelsIntegration.conceal(entity);
            } else {
                ModelsIntegration.reveal(entity);
            }
            return;
        }
        if (!variant.original() && model != null && !modeled.containsKey(id) && !roomForModel(entity, variant.group())) {
            ModelsIntegration.reveal(entity);
            return;
        }
        modeled(entity, ModelsIntegration.ensureAttached(entity, model,
                variant.group() == VariantGroup.HOSTILE ? null : entity.customName(), variant.rules().babyScale()),
                variant.group());
    }

    private boolean roomForModel(LivingEntity entity, VariantGroup group) {

        double radius = caps.settings().activeRadius();
        boolean seen = false;

        for (Player player : entity.getWorld().getPlayers()) {
            if (!within(player.getLocation(), entity.getLocation(), radius)) {
                continue;
            }
            seen = true;
            long around = modeled.entrySet().stream().filter(e -> e.getValue() == group)
                    .map(e -> Bukkit.getEntity(e.getKey())).filter(LivingEntity.class::isInstance)
                    .map(LivingEntity.class::cast).filter(ModelsIntegration::hasModel)
                    .filter(other -> within(player.getLocation(), other.getLocation(), radius)).count();
            if (around >= caps.settings().limits(group).maxModeledNearPlayer()) {
                return false;
            }
        }
        return seen;
    }

    private static boolean within(Location a, Location b, double radius) {
        return a.getWorld() == b.getWorld() && a.distanceSquared(b) <= radius * radius;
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
        modeled.remove(id);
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

        if (releaseRanched(entity)) {
            return;
        }

        trackHook.accept(entity);
        Optional<VariantDefinition> variant = variants.get(id.get());
        if (variant.isEmpty()) {
            release(entity);
            return;
        }

        applier.attachVisuals(entity, variant.get());
        loaded.add(entity.getUniqueId());

        Location at = entity.getLocation();
        caps.add(entity.getUniqueId(), variant.get().group(), chunkKey(at), at.getWorld().getName(),
                variant.get().family(), nearestPlayer(at));
    }

    /**
     * Un animal que pasó a ser de RPGRoll-Ranching deja de ser variante. Si ya llevaba el modelo de su raza,
     * Ranching se lo vuelve a poner en su siguiente pasada.
     */
    public boolean releaseRanched(LivingEntity entity) {
        if (!protectRanching.getAsBoolean() || !VariantEligibility.ranched(entity)) {
            return false;
        }
        release(entity);
        return true;
    }

    /** La deja vanilla y libera su hueco. */
    public void release(LivingEntity entity) {
        applier.strip(entity);
        loaded.remove(entity.getUniqueId());
        modeled(entity, false, null);
        caps.remove(entity.getUniqueId());
    }

    /** Tras {@code /mobadmin reload}: revisa todas las variantes cargadas contra el contenido nuevo. */
    public void rescan() {
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (Originals.is(entity) && Originals.leaves(entity) && (!originals.getAsBoolean()
                        || variantOf(entity).filter(VariantDefinition::original).isEmpty())) {
                    entity.remove();
                } else {
                    track(entity);
                }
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
