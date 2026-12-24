package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.attack.AttackParser;
import com.sack.rpgroll.mobs.attack.AttackRunner;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** {@code GRAB}: sostiene al alcanzado un rato, con su daño repartido por segundos. A uno solo a la vez. */
public final class GrabAction implements Listener {

    private static final long PULSE = 2;

    private record Hold(LivingEntity mob, Player player, int hits, double damage, double limit, double health) {
    }

    private final Function<UUID, Optional<ActiveMobState>> states;
    private final BiConsumer<Runnable, Long> later;
    private final LongSupplier clock;
    /** Por quien sostiene. */
    private final Map<UUID, Hold> holds = new HashMap<>();

    public GrabAction(Function<UUID, Optional<ActiveMobState>> states, BiConsumer<Runnable, Long> later,
            LongSupplier clock) {
        this.states = states;
        this.later = later;
        this.clock = clock;
    }

    public void run(MobAction action, MobActionContext ctx) {

        LivingEntity mob = ctx.mob();
        if (!(ctx.target() instanceof Player player) || !AttackRunner.fights(player)
                || holds.containsKey(mob.getUniqueId()) || holding(player) != null || !mob.addPassenger(player)) {
            return;
        }
        long millis = Math.clamp(AttackParser.millis(action.param("duration", "3s"), 3000), 1000, 10_000);
        int hits = (int) (millis / 1000);
        double most = VariantApplier.instance(mob, "max_health").getValue();
        Hold hold = new Hold(mob, player, hits, Double.parseDouble(action.param("damage", "1")) / hits,
                most * Double.parseDouble(action.param("release-percent", "5")) / 100, mob.getHealth());
        holds.put(mob.getUniqueId(), hold);
        // Con la boca llena no ataca.
        states.apply(mob.getUniqueId()).ifPresent(state ->
                state.restUntil(Math.max(state.nextAttackMillis(), clock.getAsLong() + millis)));
        later.accept(() -> pulse(hold, PULSE), PULSE);
    }

    private void pulse(Hold hold, long elapsed) {

        if (holds.get(hold.mob().getUniqueId()) != hold) {
            return;
        }
        if (!hold.mob().isValid() || hold.mob().isDead() || !hold.player().isValid()
                || !AttackRunner.fights(hold.player()) || !hold.mob().getPassengers().contains(hold.player())
                || hold.health() - hold.mob().getHealth() >= hold.limit()) {
            release(hold);
            return;
        }
        if (elapsed % 20 == 0) {
            ScriptedDamage.run(() -> hold.player().damage(hold.damage(), hold.mob()));
        }
        if (elapsed >= hold.hits() * 20L) {
            release(hold);
            return;
        }
        later.accept(() -> pulse(hold, elapsed + PULSE), PULSE);
    }

    private Hold holding(Player player) {
        return holds.values().stream().filter(hold -> hold.player().getUniqueId().equals(player.getUniqueId()))
                .findFirst().orElse(null);
    }

    private void release(Hold hold) {
        // Antes de soltarlo: si no, se anularía su propia bajada.
        holds.remove(hold.mob().getUniqueId());
        hold.mob().removePassenger(hold.player());
    }

    public void stop() {
        List.copyOf(holds.values()).forEach(this::release);
    }

    /** Agacharse no lo suelta. */
    @EventHandler(ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        Hold hold = event.getEntity() instanceof Player player ? holding(player) : null;
        if (hold != null && hold.mob().equals(event.getDismounted()) && hold.player().isSneaking()
                && !hold.player().isDead()) {
            event.setCancelled(true);
        }
    }

    /** Quien se desconecta montado se lleva la montura del mundo: aquí, al jefe. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Hold hold = holding(event.getPlayer());
        if (hold != null) {
            release(hold);
        }
    }

}
