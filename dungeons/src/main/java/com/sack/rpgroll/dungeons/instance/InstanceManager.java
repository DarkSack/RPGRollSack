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
import org.bukkit.Location;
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
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Las corridas instanciadas: cada grupo recibe una parcela del mundo de instancias, se pega allí la plantilla y,
 * al terminar, empieza la corrida. Si no hay parcela libre el grupo espera en la cola de esa mazmorra.
 */
public final class InstanceManager {

    private record Waiting(Team team, DungeonDifficulty difficulty) {
    }

    public enum RestartResult {
        OK,
        NOT_LEADER,
        NOT_INSTANCED,
        NOT_IN_RUN,
        /** Ya se está volviendo a pegar. */
        BUSY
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
    private final SessionRecordStore records;
    private final SuspendedRuns suspended;
    private final PlotCleaner cleaner;

    public InstanceManager(Plugin plugin, DungeonEngine engine, PlotRegistry plots, PlotBuilder builder,
            InstancesConfig config, World world, LangManager lang, SessionRecordStore records, LongSupplier clock) {
        this.plugin = plugin;
        this.engine = engine;
        this.plots = plots;
        this.builder = builder;
        this.config = config;
        this.world = world;
        this.lang = lang;
        this.records = records;
        this.suspended = new SuspendedRuns(clock, config.resumeMinutes() * 60_000L);
        this.cleaner = new PlotCleaner(config.keepInventory(), Bukkit::getPlayer);
        engine.useInstances(this::enter);
        engine.onSessionEnded(this::release);
        engine.onAllAway(engine::suspend);
        engine.onSuspended(this::suspended);
        engine.onSessionChanged(this::changed);
    }

    /**
     * Tras arrancar: las corridas guardadas cuya parcela quedó reservada esperan a su grupo; el resto no se puede
     * retomar y se borra.
     */
    public void restore(List<SessionRecord> saved) {
        for (SessionRecord record : saved) {
            boolean reserved = plots.get(record.plotIndex())
                    .filter(p -> p.state() == PlotState.RESERVED && record.sessionId().equals(p.sessionId()))
                    .isPresent();
            if (reserved) {
                suspended.add(record);
            } else {
                records.delete(record.sessionId());
            }
        }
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
        // El líder primero: la corrida lo toma de ahí (para reiniciar) y el registro conserva el orden.
        List<UUID> members = new java.util.ArrayList<>(List.of(team.leaderId()));
        team.members().stream().filter(id -> !id.equals(team.leaderId())).forEach(members::add);
        // El punto de vuelta se guarda ya: si el servidor cae mientras se pega, al volver cada uno sale aquí.
        online(members).forEach(ReturnPoint::save);
        build(plot, members, definition,
                placement -> engine.startInstanced(definition, difficulty, members, placement, 0), () -> {
                });
    }

    /**
     * Pega la parcela con una barra de avance para el grupo y, al terminar, arranca la corrida con {@code starter}.
     * Si para entonces no queda nadie conectado, o la corrida se cierra al empezar, la parcela queda libre.
     */
    private void build(Plot plot, List<UUID> members, DungeonDefinition definition,
            Function<InstancePlacement, DungeonSession> starter, Runnable started) {

        building.put(plot.index(), new HashSet<>(members));

        BossBar bar = BossBar.bossBar(lang.component("engine.instance.building", "percent", 0), 0f,
                BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        online(members).forEach(player -> player.showBossBar(bar));

        builder.build(plot, definition, percent -> {
            bar.progress(Math.max(0f, Math.min(1f, percent / 100f)));
            bar.name(lang.component("engine.instance.building", "percent", percent));
        }, () -> {
            building.remove(plot.index());
            online(members).forEach(player -> player.hideBossBar(bar));
            start(plot, definition, members, starter);
            started.run();
        });
    }

    private void start(Plot plot, DungeonDefinition definition, List<UUID> members,
            Function<InstancePlacement, DungeonSession> starter) {

        if (online(members).isEmpty()) {
            free(plot.index(), definition);
            return;
        }

        InstancePlacement placement = InstancePlacement.of(world, definition.bounds(),
                plot.originX(config.plotSpacing()), plot.originZ());
        DungeonSession session = starter.apply(placement);

        // Una sala rota cierra la corrida dentro de startInstanced, antes de apuntar la parcela.
        if (engine.session(session.id()).isEmpty()) {
            free(plot.index(), definition);
            return;
        }

        plots.setState(plot.index(), PlotState.IN_USE, session.id());
        plots.save();
        plotOfSession.put(session.id(), plot.index());
        tickets(plot, true);
        changed(session);
    }

    // ============ Suspender y retomar ============

    /** Lo que se guarda cambió: el registro en disco sigue a la corrida por si el servidor cae. */
    private void changed(DungeonSession session) {
        Integer index = plotOfSession.get(session.id());
        if (index != null) {
            records.save(recordOf(session, index));
        }
    }

    private static SessionRecord recordOf(DungeonSession session, int plotIndex) {
        return new SessionRecord(session.id(), session.dungeonId(), session.difficulty().id(), plotIndex,
                session.partyMemberIds(), session.checkpointRoomIndex(), session.retriesUsed(),
                session.sharedLivesRemaining(), session.elapsedMillis(), session.damageContribution());
    }

    /** El motor ya la suspendió: la parcela queda reservada para el grupo. */
    private void suspended(DungeonSession session) {

        Integer index = plotOfSession.remove(session.id());
        if (index == null) {
            return;
        }
        plots.get(index).ifPresent(plot -> tickets(plot, false));
        plots.setState(index, PlotState.RESERVED, session.id());
        plots.save();
        SessionRecord record = recordOf(session, index);
        records.save(record);
        suspended.add(record);
    }

    /** Entra un miembro de una corrida suspendida: se vuelve a pegar su parcela y sigue en el checkpoint. */
    public boolean tryResume(Player who) {
        Optional<SessionRecord> record = suspended.claim(who.getUniqueId());
        record.ifPresent(r -> resume(who, r));
        return record.isPresent();
    }

    public void resume(Player who, SessionRecord record) {

        DungeonDefinition definition = engine.getDungeonManager().get(record.dungeonId())
                .filter(DungeonDefinition::instanced).orElse(null);
        Plot plot = plots.get(record.plotIndex()).filter(p -> record.sessionId().equals(p.sessionId())).orElse(null);
        records.delete(record.sessionId());
        if (definition == null || plot == null) {
            if (plot != null) {
                plots.release(plot.index());
                plots.save();
            }
            return;
        }
        DungeonDifficulty difficulty = definition.difficulty(record.difficultyId())
                .orElse(definition.difficulties().get(0));

        // Si entró dentro del mundo de instancias, espera fuera mientras se pega.
        if (world.equals(who.getWorld())) {
            Location back = ReturnPoint.pending(who);
            if (back != null) {
                who.teleport(back);
            }
        }

        plots.setState(plot.index(), PlotState.BUILDING, record.sessionId());
        plots.save();
        build(plot, record.members(), definition, placement -> engine.resumeInstanced(definition, difficulty,
                record.members(), placement, record.checkpointRoomIndex(), record.retriesUsed(),
                record.sharedLivesRemaining(), record.elapsedMillis(), record.damageContribution()), () -> {
                });
    }

    /** Latido de un segundo: las suspendidas que vencieron se abandonan sin premio ni enfriamiento. */
    public void tick() {
        for (SessionRecord record : suspended.expire()) {
            records.delete(record.sessionId());
            Optional<Plot> plot = plots.get(record.plotIndex())
                    .filter(p -> record.sessionId().equals(p.sessionId()));
            if (plot.isPresent()) {
                Optional<DungeonDefinition> definition = engine.getDungeonManager().get(record.dungeonId());
                if (definition.isPresent()) {
                    free(record.plotIndex(), definition.get());
                } else {
                    plots.release(record.plotIndex());
                    plots.save();
                }
            }
        }
    }

    /** La corrida terminó: la parcela queda libre y entra el siguiente de la cola. */
    public void release(DungeonSession session) {

        Integer index = plotOfSession.remove(session.id());
        if (index == null) {
            return;
        }
        records.delete(session.id());
        Plot plot = plots.get(index).orElse(null);
        if (plot != null) {
            tickets(plot, false);
            // Con alguien dentro (en la pantalla de muerte, sin poder salir) no se limpia: lo hará el próximo pegado.
            if (!cleaner.clean(world, area(plot), session.partyMemberIds())) {
                plugin.getLogger().info("Parcela " + index + ": queda alguien de la corrida dentro; se limpia al"
                        + " volver a pegarla.");
            }
        }
        engine.getDungeonManager().get(session.dungeonId())
                .ifPresentOrElse(def -> free(index, def), () -> {
                    plots.release(index);
                    plots.save();
                });
    }

    /** {@code /dungeon restart}: solo el líder, solo instanciadas, y no mientras ya se pega. */
    public RestartResult restart(Player leader) {

        DungeonSession session = engine.findSessionByPlayer(leader.getUniqueId()).orElse(null);
        if (session == null) {
            return RestartResult.NOT_IN_RUN;
        }
        if (session.placement() == null) {
            return RestartResult.NOT_INSTANCED;
        }
        if (!leader.getUniqueId().equals(session.leaderId())) {
            return RestartResult.NOT_LEADER;
        }
        Integer index = plotOfSession.get(session.id());
        if (index == null || session.paused()
                || plots.get(index).map(p -> p.state() == PlotState.BUILDING).orElse(true)) {
            return RestartResult.BUSY;
        }

        engine.pauseForRestart(session);
        rebuild(session, () -> engine.restartFromStart(session));
        return RestartResult.OK;
    }

    /**
     * {@code /dungeonadmin instance reset}: abandona las corridas indicadas (vivas o suspendidas), con los jugadores a
     * su punto de vuelta y las parcelas libres.
     *
     * @param target id de corrida, id de mazmorra o {@code all}
     * @return cuántas corridas cerró
     */
    public int reset(String target) {

        java.util.function.BiPredicate<UUID, String> matches = (sessionId, dungeonId) -> target.equalsIgnoreCase("all")
                || target.equalsIgnoreCase(dungeonId) || target.equalsIgnoreCase(sessionId.toString());
        int count = 0;

        for (DungeonSession session : List.copyOf(engine.getActiveSessions())) {
            if (session.placement() != null && matches.test(session.id(), session.dungeonId())) {
                DungeonDefinition definition = engine.getDungeonManager().get(session.dungeonId()).orElse(null);
                if (definition != null) {
                    session.setPaused(false);
                    engine.abandon(session, definition);
                    count++;
                }
            }
        }

        for (SessionRecord record : suspended.removeIf(r -> matches.test(r.sessionId(), r.dungeonId()))) {
            records.delete(record.sessionId());
            plots.get(record.plotIndex()).filter(p -> record.sessionId().equals(p.sessionId()))
                    .ifPresent(p -> engine.getDungeonManager().get(record.dungeonId()).ifPresentOrElse(
                            def -> free(p.index(), def), () -> {
                                plots.release(p.index());
                                plots.save();
                            }));
            count++;
        }
        return count;
    }

    /** Las parcelas para {@code /dungeonadmin instance list}. */
    public List<Plot> plots() {
        return plots.all();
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
            // Pudo suspenderse o acabar mientras se pegaba: entonces la parcela ya tiene otro estado.
            if (engine.session(session.id()).isPresent()) {
                plots.setState(index, PlotState.IN_USE, session.id());
                plots.save();
            }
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

    private BoundingBox area(Plot plot) {
        int x0 = plot.originX(config.plotSpacing());
        int[] box = plot.box();
        return new BoundingBox(x0, box[3], plot.originZ(), x0 + box[0], box[3] + box[1], plot.originZ() + box[2]);
    }

    /** Al reiniciar, con el grupo dentro: fuera objetos tirados, flechas y mobs sueltos. */
    private void removeLeftovers(Plot plot) {
        for (Entity entity : world.getNearbyEntities(area(plot))) {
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
