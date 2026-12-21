package com.sack.rpgroll.traders.integration;

import com.sack.rpgroll.dungeons.DungeonsPlugin;
import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.engine.DungeonSession;
import com.sack.rpgroll.dungeons.registry.ActionRegistry;
import com.sack.rpgroll.dungeons.registry.BuiltinDungeonActions;
import com.sack.rpgroll.dungeons.registry.DungeonActionContext;
import com.sack.rpgroll.traders.listener.GoalListener;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;

import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Los comerciantes de mazmorra de RPGRoll-Dungeons: la acción {@code TRADER} de sus triggers pone uno por partida, y se va
 * cuando la partida acaba. Solo se carga si el plugin está activo.
 */
public final class DungeonLink {

    /** Sin {@code lifetime} dura lo que la partida; esto es solo por si no acabara nunca. */
    private static final Duration WHOLE_RUN = Duration.ofDays(1);

    private final Function<UUID, Optional<DungeonSession>> runs;
    private final BiFunction<DungeonSession, DungeonPoint, Location> locate;
    private final TraderSpawnService spawns;
    private final TraderRegistry registry;
    private final Logger log;
    /** Partida → comerciante → su ejemplar. */
    private final Map<UUID, Map<String, UUID>> placed = new HashMap<>();
    private final Set<String> warned = new HashSet<>();

    /** @param locate un punto del YAML de la mazmorra en el mundo donde se juega esa partida */
    DungeonLink(ActionRegistry actions, Function<UUID, Optional<DungeonSession>> runs,
                BiFunction<DungeonSession, DungeonPoint, Location> locate, TraderSpawnService spawns,
                TraderRegistry registry, Logger log) {
        this.runs = runs;
        this.locate = locate;
        this.spawns = spawns;
        this.registry = registry;
        this.log = log;
        actions.register("TRADER", this::place);
    }

    public static DungeonLink of(Plugin dungeons, TraderSpawnService spawns, TraderRegistry registry, Logger log) {
        DungeonsPlugin plugin = (DungeonsPlugin) dungeons;
        return new DungeonLink(plugin.getActionRegistry(), plugin.getEngine()::session, plugin.getEngine()::locate, spawns,
                registry, log);
    }

    /** Cuándo completó cada jugador cada mazmorra, para los contratos. */
    public static DungeonClears clears(Plugin dungeons, GoalListener.Progress progress) {
        var states = ((DungeonsPlugin) dungeons).getStateManager();
        return new DungeonClears(id -> states.getOrLoad(id).allCompletions(), progress);
    }

    private void place(DungeonAction action, DungeonActionContext ctx) {
        String id = action.param("trader", "").trim().toLowerCase(Locale.ROOT);
        TraderDef trader = registry.trader(id).orElse(null);
        if (trader == null) {
            warn("la acción TRADER pide un comerciante que no existe: \"" + id + "\"");
            return;
        }
        DungeonSession run = ctx.sessionId() == null ? null : runs.apply(ctx.sessionId()).orElse(null);
        Location at = run == null ? null : where(action, ctx, run);
        if (at == null || placed.getOrDefault(ctx.sessionId(), Map.of()).containsKey(id)) {
            return;
        }
        Duration own = trader.spawn() == null ? null : trader.spawn().lifetime();
        spawns.summon(trader, at, own == null ? WHOLE_RUN : own).ifPresent(i ->
                placed.computeIfAbsent(ctx.sessionId(), s -> new HashMap<>()).put(id, i.id()));
    }

    /** En {@code x}, {@code y}, {@code z} (y {@code yaw}) del YAML de la mazmorra; si no los lleva, donde pasó la acción. */
    private Location where(DungeonAction action, DungeonActionContext ctx, DungeonSession run) {
        Location here = BuiltinDungeonActions.resolveLocation(ctx);
        if (here == null || action.param("x", "").isBlank()) {
            return here;
        }
        try {
            return locate.apply(run, new DungeonPoint(here.getWorld().getName(), number(action, "x"), number(action, "y"),
                    number(action, "z"), (float) Double.parseDouble(action.param("yaw", "0")), 0));
        } catch (NumberFormatException e) {
            warn("la acción TRADER de " + action.param("trader", "") + " necesita x, y, z con números");
            return here;
        }
    }

    private static double number(DungeonAction action, String key) {
        return Double.parseDouble(action.param(key, ""));
    }

    private void warn(String what) {
        if (warned.add(what)) {
            log.warning("✘ RPGRoll-Dungeons: " + what + ".");
        }
    }

    /** Cada segundo: los de una partida que ya no está en marcha se van con ella. */
    public void tick() {
        placed.entrySet().removeIf(e -> {
            if (runs.apply(e.getKey()).isPresent()) {
                return false;
            }
            e.getValue().values().forEach(spawns::despawn);
            return true;
        });
    }
}
