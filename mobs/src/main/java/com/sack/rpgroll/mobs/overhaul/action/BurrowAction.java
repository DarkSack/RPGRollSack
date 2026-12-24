package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.attack.AttackParser;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.flight.Sky;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * {@code BURROW}: se hunde con sus partes y sale en la marca. En {@code start}, con {@code duration} igual al
 * {@code warn} del ataque, sale justo cuando el golpe cae.
 */
public final class BurrowAction {

    private static final long LONGEST = 5000;
    private static final long TRAIL_TICKS = 4;

    private final Function<UUID, Optional<ActiveMobState>> states;
    private final Sky sky;
    private final BiConsumer<Runnable, Long> later;
    private final BiConsumer<LivingEntity, Boolean> parts;
    private final Consumer<LivingEntity> show;

    /**
     * @param parts esconde o devuelve sus partes
     * @param show  le vuelve a poner su modelo
     */
    public BurrowAction(Function<UUID, Optional<ActiveMobState>> states, Sky sky, BiConsumer<Runnable, Long> later,
            BiConsumer<LivingEntity, Boolean> parts, Consumer<LivingEntity> show) {
        this.states = states;
        this.sky = sky;
        this.later = later;
        this.parts = parts;
        this.show = show;
    }

    public void run(MobAction action, MobActionContext ctx) {

        LivingEntity mob = ctx.mob();
        ActiveMobState state = states.apply(mob.getUniqueId()).orElse(null);
        if (state == null || state.buried() || state.airborne()) {
            return;
        }
        long ticks = Math.clamp(AttackParser.millis(action.param("duration", "1500ms"), 1500), 100, LONGEST) / 50;
        Location from = mob.getLocation();
        Location to = exit(mob, ctx);
        state.buried(true);
        ModelsIntegration.remove(mob);
        ModelsIntegration.conceal(mob);
        parts.accept(mob, true);
        dust(from, 40);
        // Primero la salida: a igual tick, sale antes de que el ataque reparta su golpe.
        later.accept(() -> emerge(mob, state, to), ticks);
        for (long at = TRAIL_TICKS; at < ticks; at += TRAIL_TICKS) {
            Vector done = to.toVector().subtract(from.toVector()).multiply(at / (double) ticks);
            later.accept(() -> {
                if (state.buried() && mob.isValid()) {
                    dust(from.clone().add(done), 12);
                }
            }, at);
        }
    }

    /** La marca, si cabe en ella; si no, donde está. */
    private Location exit(LivingEntity mob, MobActionContext ctx) {
        Location at = mob.getLocation();
        Location mark = !ctx.marks().isEmpty() ? ctx.marks().getFirst()
                : ctx.target() != null ? ctx.target().getLocation() : null;
        Location floor = mark == null ? null : sky.floor(mark);
        if (floor == null || sky.above(floor, 0) < mob.getHeight()) {
            return at;
        }
        Location exit = floor.clone();
        exit.setYaw(at.getYaw());
        return exit;
    }

    private void emerge(LivingEntity mob, ActiveMobState state, Location to) {
        state.buried(false);
        if (!mob.isValid() || mob.isDead()) {
            return;
        }
        mob.teleport(to);
        show.accept(mob);
        parts.accept(mob, false);
        dust(to, 60);
        to.getWorld().playSound(to, "entity.warden.emerge", 1.5f, 1.4f);
    }

    private static void dust(Location at, int count) {
        World world = at.getWorld();
        BlockData ground = at.clone().add(0, -0.5, 0).getBlock().getBlockData();
        world.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), count, 0.8, 0.1, 0.8, ground);
    }

}
