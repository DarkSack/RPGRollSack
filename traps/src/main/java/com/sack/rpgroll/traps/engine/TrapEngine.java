package com.sack.rpgroll.traps.engine;

import com.sack.rpgroll.traps.access.Allies;
import com.sack.rpgroll.traps.access.TrapTargetRules;
import com.sack.rpgroll.traps.access.TrapTargetRules.TargetFacts;
import com.sack.rpgroll.traps.condition.TrapConditionContext;
import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.item.TrapItemConfig;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.TrapActionContext;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Motor central: decide si una instancia colocada puede dispararse, ejecuta
 * sus acciones y condiciones, avanza su state machine y persiste el
 * resultado. También corre el tick periódico que re-evalúa los triggers sin
 * evento vanilla (PROXIMITY/LINE_OF_SIGHT/TIMER) y expira cooldowns.
 * <p>
 * Nota de diseño: para TIMER se reusa {@code cooldownMillis} como el
 * período del temporizador (en vez de un reloj paralelo) — una trampa TIMER
 * simplemente reintenta dispararse en cada tick mientras está ARMED, y el
 * propio cooldown post-disparo ya define cada cuánto vuelve a hacerlo. El
 * campo {@code trigger.params.interval-seconds} queda como documentación
 * para el admin (usarlo para fijar el cooldown de la trampa), no como un
 * segundo reloj independiente — evita duplicar estado sin necesidad.
 */
public class TrapEngine {

    private final Plugin plugin;
    private final TrapManager trapManager;
    private final PlacedTrapManager placedTrapManager;
    private final TrapActionRegistry actionRegistry;
    private final TrapConditionEvaluator conditionEvaluator;

    public TrapEngine(Plugin plugin, TrapManager trapManager, PlacedTrapManager placedTrapManager,
            TrapActionRegistry actionRegistry, TrapConditionEvaluator conditionEvaluator) {
        this.plugin = plugin;
        this.trapManager = trapManager;
        this.placedTrapManager = placedTrapManager;
        this.actionRegistry = actionRegistry;
        this.conditionEvaluator = conditionEvaluator;
    }

    /** Intenta disparar una instancia ya resuelta — usado por los listeners de evento. */
    public boolean tryTrigger(PlacedTrap placed, TriggerContext ctx) {

        if (placed.state() != TrapState.ARMED) {
            return false;
        }

        Optional<TrapDefinition> definitionOpt = trapManager.get(placed.trapId());
        if (definitionOpt.isEmpty()) {
            return false;
        }

        TrapDefinition definition = definitionOpt.get();

        // Sin objetivo (TIMER, REDSTONE) no hay a quién filtrar: dispara como cualquier trampa.
        if (placed.isOwned() && ctx.target() != null && !affects(placed, ctx.target())) {
            return false;
        }

        if (!conditionEvaluator.evaluateAll(definition.conditions(), new TrapConditionContext(ctx.triggeringPlayer()))) {
            return false;
        }

        execute(placed, definition, ctx);
        return true;
    }

    /**
     * Fuerza el disparo de una instancia por su placementId, ignorando quién
     * la llamó — usado por cadenas (TRIGGER_TRAP) y por
     * {@code /trapadmin forcetrigger}. Sigue respetando estado/condiciones/
     * cooldown/cargas de la trampa objetivo, no las salta.
     */
    public boolean forceTrigger(String placementId, LivingEntity target) {

        Optional<PlacedTrap> placedOpt = placedTrapManager.get(placementId);
        if (placedOpt.isEmpty()) {
            plugin.getLogger().warning("✘ forceTrigger: no existe la instancia '" + placementId + "'.");
            return false;
        }

        return tryTrigger(placedOpt.get(), TriggerContext.of(target));
    }

    /** Lo que importa del objetivo para las reglas de una trampa con dueño (también lo usan las acciones de área). */
    public TargetFacts facts(PlacedTrap placed, LivingEntity target) {

        boolean player = target instanceof Player;
        GameMode mode = target instanceof Player p ? p.getGameMode() : null;
        // Allies.isAlly revienta con dueño null: solo se pregunta en trampas con dueño y por jugadores.
        boolean ally = player && placed.isOwned() && Allies.isAlly(placed.owner(), target.getUniqueId());
        World world = target.getWorld();

        return new TargetFacts(player, target instanceof Enemy,
                mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR, ally, world != null && world.getPVP());
    }

    /** Para disparar basta con que la trampa le afecte, aunque la acción no sea dañina. */
    private boolean affects(PlacedTrap placed, LivingEntity target) {
        return TrapTargetRules.affects(placed.isOwned(), facts(placed, target), false,
                plugin.getConfig().getBoolean("players.mobs-trigger", true));
    }

    private void execute(PlacedTrap placed, TrapDefinition definition, TriggerContext ctx) {

        PlacedTrap triggered = placed.withState(TrapState.TRIGGERED);
        placedTrapManager.update(triggered);

        TrapActionContext actionContext = new TrapActionContext(triggered, definition, ctx.target(), this,
                null, null);
        actionRegistry.executeAll(definition.actions(), actionContext);

        applyDisguiseReveal(triggered, definition);

        // Las de jugador no siguen la cadena: no puede disparar trampas de mapa ni de otros.
        for (String chainedId : placed.isOwned() ? List.<String>of() : definition.chain()) {
            chainTargets(chainedId).forEach(target -> tryTrigger(target, ctx));
        }

        int chargesRemaining = definition.hasInfiniteCharges() ? -1 : Math.max(0, triggered.chargesRemaining() - 1);

        if (!definition.hasInfiniteCharges() && chargesRemaining <= 0) {
            // Gastada no vuelve nunca (nadie la repone): guardarla solo llenaba locations.yml de minas ya explotadas
            // que el listener recorría en cada paso.
            restoreDepletedBlock(triggered);
            placedTrapManager.remove(triggered.placementId());
            return;
        }

        if (definition.cooldownMillis() > 0) {
            long expiresAt = System.currentTimeMillis() + definition.cooldownMillis();
            placedTrapManager.update(triggered.withCharges(chargesRemaining).withState(TrapState.COOLDOWN)
                    .withCooldownExpiresAt(expiresAt));
        } else {
            // Vuelve a ARMED directamente (sin pasar por COOLDOWN) — a diferencia de tick(),
            // que restaura el disguise al expirar el cooldown, este camino se lo saltaba y el
            // bloque se quedaba en revealedMaterial para siempre en trampas sin cooldown.
            restoreDisguise(triggered, definition);
            placedTrapManager.update(triggered.withCharges(chargesRemaining).withState(TrapState.ARMED));
        }
    }

    /** Instancias colocadas cuyo tipo coincide con un id de la cadena. */
    private List<PlacedTrap> chainTargets(String chainedTrapId) {

        List<PlacedTrap> targets = new ArrayList<>();

        for (PlacedTrap placed : placedTrapManager.getAll()) {
            if (placed.trapId().equalsIgnoreCase(chainedTrapId)) {
                targets.add(placed);
            }
        }

        return targets;
    }

    private void applyDisguiseReveal(PlacedTrap placed, TrapDefinition definition) {

        if (!definition.disguise().isActive() || definition.disguise().revealedMaterial() == null) {
            return;
        }

        Location location = placed.primaryLocation();
        if (location != null) {
            location.getBlock().setType(definition.disguise().revealedMaterial());
        }
    }

    /** Trampa de jugador gastada: el bloque vuelve a su camuflaje, o al bloque del ítem, antes de quitarla. */
    private void restoreDepletedBlock(PlacedTrap placed) {

        if (!placed.isOwned()) {
            return;
        }

        Location location = placed.primaryLocation();
        if (location != null) {
            location.getBlock().setType(placed.camouflage() != null ? placed.camouflage()
                    : TrapItemConfig.of(placed.trapId()).orElse(TrapItemConfig.none()).block());
        }
    }

    private void restoreDisguise(PlacedTrap placed, TrapDefinition definition) {

        // Trampa de jugador camuflada: al rearmarse se ve su camuflaje (pudo cambiarlo en cooldown).
        Material visible = placed.isOwned() && placed.camouflage() != null ? placed.camouflage()
                : definition.disguise().isActive() ? definition.disguise().visibleMaterial() : null;
        if (visible == null) {
            return;
        }

        Location location = placed.primaryLocation();
        if (location != null) {
            location.getBlock().setType(visible);
        }
    }

    /** @param intervalTicks intervalo del tick periódico, leído de config.yml ("engine.tick-interval-ticks"). */
    public void start(long intervalTicks) {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, intervalTicks, intervalTicks);
    }

    // Visible en el paquete para las pruebas; en el servidor lo llama el scheduler de start().
    void tick() {

        long now = System.currentTimeMillis();
        List<PlacedTrap> snapshot = List.copyOf(placedTrapManager.getAll());

        for (PlacedTrap placed : snapshot) {

            Optional<TrapDefinition> definitionOpt = trapManager.get(placed.trapId());
            if (definitionOpt.isEmpty()) {
                continue;
            }

            TrapDefinition definition = definitionOpt.get();

            // Trampa de jugador en chunk sin cargar: ni se rearma ni busca a nadie. Las de mapa siguen como antes.
            if (placed.isOwned() && !chunkLoaded(placed)) {
                continue;
            }

            if (placed.state() == TrapState.COOLDOWN && placed.cooldownExpiresAtMillis() <= now) {
                PlacedTrap rearmed = placed.withState(TrapState.ARMED);
                placedTrapManager.update(rearmed);
                restoreDisguise(rearmed, definition);
                placed = rearmed;
            }

            if (placed.state() != TrapState.ARMED || !definition.trigger().isPolled()) {
                continue;
            }

            PlacedTrap current = placed;

            switch (definition.trigger()) {
                case TIMER -> tryTrigger(current, TriggerContext.none());
                case PROXIMITY -> findNearby(current, definition).ifPresent(
                        target -> tryTrigger(current, TriggerContext.of(target)));
                case LINE_OF_SIGHT -> findVisible(current, definition).ifPresent(
                        target -> tryTrigger(current, TriggerContext.of(target)));
                default -> {
                }
            }
        }
    }

    private static boolean chunkLoaded(PlacedTrap placed) {
        World world = Bukkit.getWorld(placed.world());
        return world != null && world.isChunkLoaded(placed.x() >> 4, placed.z() >> 4);
    }

    /** Jugadores del mundo y, en trampas con dueño, también los mobs hostiles del radio. */
    private List<LivingEntity> candidates(PlacedTrap placed, Location anchor, double radius) {

        List<LivingEntity> candidates = new ArrayList<>(anchor.getWorld().getPlayers());

        if (placed.isOwned()) {
            // shortcut: mobs solo en el radio alrededor del ancla; si algún día hay zonas con dueño, buscar en su caja.
            for (Entity entity : anchor.getWorld().getNearbyEntities(anchor, radius, radius, radius)) {
                if (entity instanceof Enemy && entity instanceof LivingEntity living) {
                    candidates.add(living);
                }
            }
        }

        return candidates;
    }

    /**
     * En las de dueño se salta a quien no le afecta (el dueño, un aliado) para no tapar a un intruso que esté al lado.
     * Se mira después de la distancia: las reglas consultan Guilds por reflexión y no merece hacerlo con los lejanos.
     */
    private boolean eligible(PlacedTrap placed, LivingEntity target) {
        return !placed.isOwned() || affects(placed, target);
    }

    private Optional<LivingEntity> findNearby(PlacedTrap placed, TrapDefinition definition) {

        Location anchor = placed.primaryLocation();
        if (anchor == null) {
            return Optional.empty();
        }

        for (LivingEntity target : candidates(placed, anchor, definition.radius())) {
            boolean inRange = placed.isZone() ? placed.contains(target.getLocation())
                    : target.getLocation().distance(anchor) <= definition.radius();
            if (inRange && eligible(placed, target)) {
                return Optional.of(target);
            }
        }

        return Optional.empty();
    }

    private Optional<LivingEntity> findVisible(PlacedTrap placed, TrapDefinition definition) {

        Location anchor = placed.primaryLocation();
        if (anchor == null) {
            return Optional.empty();
        }

        Location eye = anchor.clone().add(0.5, 0.5, 0.5);

        for (LivingEntity target : candidates(placed, anchor, definition.radius())) {

            if (target.getLocation().distance(anchor) > definition.radius() || !eligible(placed, target)) {
                continue;
            }

            RayTraceResult trace = anchor.getWorld().rayTraceBlocks(eye, target.getEyeLocation().toVector()
                    .subtract(eye.toVector()).normalize(), definition.radius(), FluidCollisionMode.NEVER, true);

            if (trace == null || trace.getHitBlock() == null) {
                return Optional.of(target);
            }
        }

        return Optional.empty();
    }


    /** El plugin dueño del motor, para acciones que necesitan programar tareas. */
    public Plugin getPlugin() {
        return plugin;
    }

}
