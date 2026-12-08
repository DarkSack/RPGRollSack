package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonEngine.EnterResult;
import com.sack.rpgroll.dungeons.engine.DungeonSession;
import com.sack.rpgroll.dungeons.engine.InstancePlacement;
import com.sack.rpgroll.dungeons.engine.ReturnPoint;
import com.sack.rpgroll.guilds.team.Team;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Las corridas instanciadas: cada grupo recibe una parcela del mundo de instancias, se pega allí la plantilla y,
 * al terminar, empieza la corrida. Si no hay parcela libre el grupo espera en la cola de esa mazmorra.
 */
public final class InstanceManager {

    private record Waiting(Team team, DungeonDifficulty difficulty) {
    }

    private final Plugin plugin;
    private final DungeonEngine engine;
    private final PlotRegistry plots;
    private final PlotBuilder builder;
    private final InstancesConfig config;
    private final World world;
    private final LangManager lang;

    /** Parcelas en obra y los miembros del grupo que espera cada una. */
    private final Map<Integer, Set<UUID>> building = new HashMap<>();
    private final Map<String, Deque<Waiting>> queues = new HashMap<>();
    private final Map<UUID, Integer> plotOfSession = new HashMap<>();

    public InstanceManager(Plugin plugin, DungeonEngine engine, PlotRegistry plots, PlotBuilder builder,
            InstancesConfig config, World world, LangManager lang) {
        this.plugin = plugin;
        this.engine = engine;
        this.plots = plots;
        this.builder = builder;
        this.config = config;
        this.world = world;
        this.lang = lang;
        engine.useInstances(this::enter);
        engine.onSessionEnded(this::release);
    }

    /** El motor ya comprobó tamaño del grupo, dificultad, cooldown y que la mazmorra se puede jugar. */
    public EnterResult enter(Team team, DungeonDefinition definition, DungeonDifficulty difficulty) {

        if (team.members().stream().anyMatch(this::isBuildingFor)) {
            return EnterResult.ALREADY_RUNNING;
        }

        Deque<Waiting> queue = queues.computeIfAbsent(key(definition), k -> new ArrayDeque<>());
        if (queue.stream().anyMatch(w -> w.team().leaderId().equals(team.leaderId()))) {
            return EnterResult.OK_QUEUED;
        }

        Optional<Plot> plot = allocate(definition);
        if (plot.isEmpty()) {
            queue.add(new Waiting(team, difficulty));
            return EnterResult.OK_QUEUED;
        }

        build(plot.get(), team, definition, difficulty);
        return EnterResult.OK_BUILDING;
    }

    private Optional<Plot> allocate(DungeonDefinition definition) {
        Optional<Plot> plot = plots.allocate(definition.id(), definition.instance().maxInstances(),
                definition.bounds().blockSize(), (int) Math.floor(definition.bounds().minY()));
        plot.ifPresent(p -> plots.save());
        return plot;
    }

    private boolean isBuildingFor(UUID memberId) {
        return building.values().stream().anyMatch(members -> members.contains(memberId));
    }

    private void build(Plot plot, Team team, DungeonDefinition definition, DungeonDifficulty difficulty) {

        List<UUID> members = List.copyOf(team.members());
        building.put(plot.index(), new HashSet<>(members));

        // El punto de vuelta se guarda ya: si el servidor cae mientras se pega, al volver cada uno sale aquí.
        online(members).forEach(ReturnPoint::save);

        BossBar bar = BossBar.bossBar(lang.component("engine.instance.building", "percent", 0), 0f,
                BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        online(members).forEach(player -> player.showBossBar(bar));

        builder.build(plot, definition, percent -> {
            bar.progress(Math.max(0f, Math.min(1f, percent / 100f)));
            bar.name(lang.component("engine.instance.building", "percent", percent));
        }, () -> {
            building.remove(plot.index());
            online(members).forEach(player -> player.hideBossBar(bar));
            start(plot, definition, difficulty, members);
        });
    }

    private void start(Plot plot, DungeonDefinition definition, DungeonDifficulty difficulty, List<UUID> members) {

        if (online(members).isEmpty()) {
            free(plot.index(), definition);
            return;
        }

        InstancePlacement placement = InstancePlacement.of(world, definition.bounds(),
                plot.originX(config.plotSpacing()), plot.originZ());
        DungeonSession session = engine.startInstanced(definition, difficulty, members, placement, 0);

        // Una sala rota cierra la corrida dentro de startInstanced, antes de apuntar la parcela.
        if (engine.session(session.id()).isEmpty()) {
            free(plot.index(), definition);
            return;
        }

        plots.setState(plot.index(), PlotState.IN_USE, session.id());
        plots.save();
        plotOfSession.put(session.id(), plot.index());
        tickets(plot, true);
    }

    /** La corrida terminó: la parcela queda libre y entra el siguiente de la cola. */
    public void release(DungeonSession session) {

        Integer index = plotOfSession.remove(session.id());
        if (index == null) {
            return;
        }
        Plot plot = plots.get(index).orElse(null);
        if (plot != null) {
            tickets(plot, false);
            removeLeftovers(plot);
        }
        engine.getDungeonManager().get(session.dungeonId())
                .ifPresentOrElse(def -> free(index, def), () -> {
                    plots.release(index);
                    plots.save();
                });
    }

    /** Vuelve a pegar la parcela de una corrida en marcha (reinicio); {@code then} al terminar. */
    public void rebuild(DungeonSession session, Runnable then) {

        Integer index = plotOfSession.get(session.id());
        DungeonDefinition definition = engine.getDungeonManager().get(session.dungeonId()).orElse(null);
        Plot plot = index == null ? null : plots.get(index).orElse(null);
        if (plot == null || definition == null) {
            then.run();
            return;
        }

        plots.setState(index, PlotState.BUILDING, session.id());
        removeLeftovers(plot);
        builder.build(plot, definition, percent -> {
        }, () -> {
            plots.setState(index, PlotState.IN_USE, session.id());
            plots.save();
            then.run();
        });
    }

    private void free(int index, DungeonDefinition definition) {
        plots.release(index);
        plots.save();
        promote(definition);
    }

    private void promote(DungeonDefinition definition) {

        Deque<Waiting> queue = queues.get(key(definition));
        while (queue != null && !queue.isEmpty()) {

            Waiting next = queue.peek();
            if (!ready(next.team())) {
                queue.poll();
                continue;
            }

            Optional<Plot> plot = allocate(definition);
            if (plot.isEmpty()) {
                return;
            }
            queue.poll();
            online(next.team().members()).forEach(player -> player.sendMessage(
                    ComponentUtils.parse(lang.raw("engine.queue.your_turn"))
                            .append(ComponentUtils.parse(definition.displayName()))));
            build(plot.get(), next.team(), definition, next.difficulty());
            return;
        }
    }

    private boolean ready(Team team) {
        return Bukkit.getPlayer(team.leaderId()) != null && team.members().stream()
                .noneMatch(id -> engine.findSessionByPlayer(id).isPresent() || isBuildingFor(id));
    }

    /** Mientras se juega, los chunks de la parcela no se descargan. */
    private void tickets(Plot plot, boolean hold) {

        int x0 = plot.originX(config.plotSpacing());
        int z0 = plot.originZ();
        int[] box = plot.box();
        for (int cx = x0 >> 4; cx <= (x0 + box[0] - 1) >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= (z0 + box[2] - 1) >> 4; cz++) {
                if (hold) {
                    world.addPluginChunkTicket(cx, cz, plugin);
                } else {
                    world.removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    /** Lo que quedó en la parcela (objetos tirados, flechas, mobs sueltos). */
    private void removeLeftovers(Plot plot) {

        int x0 = plot.originX(config.plotSpacing());
        int[] box = plot.box();
        BoundingBox area = new BoundingBox(x0, box[3], plot.originZ(), x0 + box[0], box[3] + box[1],
                plot.originZ() + box[2]);
        for (Entity entity : world.getNearbyEntities(area)) {
            if (!(entity instanceof Player)) {
                entity.remove();
            }
        }
    }

    private static List<Player> online(java.util.Collection<UUID> members) {
        return members.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }

    private static String key(DungeonDefinition definition) {
        return definition.id().toLowerCase();
    }
}
