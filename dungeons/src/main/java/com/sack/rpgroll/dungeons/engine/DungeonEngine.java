package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.common.integration.VaultEconomy;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonObjectiveType;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.core.DungeonTrigger;
import com.sack.rpgroll.dungeons.core.DungeonValidator;
import com.sack.rpgroll.dungeons.core.LootScope;
import com.sack.rpgroll.dungeons.core.ReviveMode;
import com.sack.rpgroll.dungeons.integration.ItemsIntegration;
import com.sack.rpgroll.dungeons.integration.MobsIntegration;
import com.sack.rpgroll.dungeons.integration.QuestsIntegration;
import com.sack.rpgroll.guilds.team.Team;
import com.sack.rpgroll.dungeons.player.DungeonPlayerStateManager;
import com.sack.rpgroll.dungeons.ranking.DungeonRankingManager;
import com.sack.rpgroll.dungeons.ranking.DungeonRunResult;
import com.sack.rpgroll.dungeons.registry.ActionRegistry;
import com.sack.rpgroll.dungeons.registry.BuiltinDungeonActions;
import com.sack.rpgroll.dungeons.registry.DungeonActionContext;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.WeatherType;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/**
 * Orquesta el ciclo de vida completo de una corrida: entrar (o encolarse
 * si la dungeon está ocupada), avanzar de sala en sala, oleadas, jefes,
 * objetivos, muerte/revivir, y el cierre final (loot, cooldown, ranking).
 * Es el único lugar que muta {@link DungeonSession} — listeners y
 * comandos solo llaman a estos métodos.
 */
public class DungeonEngine {

    private final org.bukkit.plugin.Plugin plugin;
    private final DungeonManager dungeonManager;
    private final DungeonPlayerStateManager stateManager;
    private final DungeonRankingManager rankingManager;
    private final ActionRegistry actionRegistry;
    private final LangManager lang;
    private final LongSupplier clock;

    private DungeonValidator validator;
    /** Por id de corrida: una de sitio fijo por mazmorra, varias si es instanciada. */
    private final Map<UUID, DungeonSession> activeSessions = new LinkedHashMap<>();
    private final Map<String, Deque<QueueEntry>> waitingQueues = new HashMap<>();
    private final Map<UUID, BossBar> timeBars = new HashMap<>();

    private record QueueEntry(Team team, String difficultyId) {
    }

    /** Quién decide la entrada a una mazmorra instanciada (parcela, cola y pegado). */
    @FunctionalInterface
    public interface InstanceGate {
        EnterResult enter(Team team, DungeonDefinition definition, DungeonDifficulty difficulty);
    }

    private InstanceGate instanceGate;
    private java.util.function.IntSupplier reconnectSeconds = () -> 300;
    private java.util.function.Consumer<DungeonSession> allAway = session -> {
    };
    private java.util.function.Consumer<DungeonSession> suspended = session -> {
    };
    private java.util.function.Consumer<DungeonSession> changed = session -> {
    };
    private java.util.function.Consumer<DungeonSession> sessionEnded = session -> {
    };

    public enum EnterResult {
        OK_STARTED,
        OK_QUEUED,
        /** Instanciada: se está preparando su parcela; la corrida empieza al terminar. */
        OK_BUILDING,
        ALREADY_RUNNING,
        PARTY_TOO_SMALL,
        PARTY_TOO_LARGE,
        ON_COOLDOWN,
        DIFFICULTY_NOT_FOUND,
        /** Le falta algo para poder jugarse (un jefe, una oleada entera, un mundo): ver {@link DungeonValidator}. */
        NOT_READY
    }

    public DungeonEngine(org.bukkit.plugin.Plugin plugin, DungeonManager dungeonManager,
            DungeonPlayerStateManager stateManager, DungeonRankingManager rankingManager,
            ActionRegistry actionRegistry, LangManager lang) {
        this(plugin, dungeonManager, stateManager, rankingManager, actionRegistry, lang, System::currentTimeMillis);
    }

    /** {@code clock} en milisegundos: las pruebas lo adelantan a mano. */
    DungeonEngine(org.bukkit.plugin.Plugin plugin, DungeonManager dungeonManager,
            DungeonPlayerStateManager stateManager, DungeonRankingManager rankingManager,
            ActionRegistry actionRegistry, LangManager lang, LongSupplier clock) {
        this.clock = clock;
        this.plugin = plugin;
        this.dungeonManager = dungeonManager;
        this.stateManager = stateManager;
        this.rankingManager = rankingManager;
        this.actionRegistry = actionRegistry;
        this.lang = lang;
        useTemplates(name -> java.util.Optional.empty(), 1024);

        // Vive aquí y no con las demás acciones porque la criatura tiene que quedar apuntada en la corrida.
        actionRegistry.register("SPAWN_MOB", (action, ctx) -> {

            String mobId = action.param("mob", "");
            int amount = Integer.parseInt(action.param("amount", "1"));
            Location location = BuiltinDungeonActions.resolveLocation(ctx);
            DungeonSession session = ctx.sessionId() != null ? findSessionById(ctx.sessionId()) : null;

            if (mobId.isBlank() || location == null) {
                return;
            }

            for (int i = 0; i < amount; i++) {
                MobsIntegration.spawnMob(mobId, location).ifPresent(entity -> {
                    if (session != null) {
                        prepare(entity, session);
                        session.trackExtraEntity(entity.getUniqueId());
                    }
                });
            }
        });

        actionRegistry.register("PROGRESS_OBJECTIVE", (action, ctx) -> {

            DungeonSession session = ctx.sessionId() != null ? findSessionById(ctx.sessionId()) : null;
            if (session == null) {
                return;
            }

            DungeonObjectiveType type;
            try {
                type = DungeonObjectiveType.valueOf(action.param("objective", "").toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return;
            }

            int amount = Integer.parseInt(action.param("amount", "1"));
            progressObjective(session, ctx.definition(), type, Map.of(), amount);
        });
    }

    public DungeonManager getDungeonManager() {
        return dungeonManager;
    }

    /**
     * De dónde sale el tamaño de la plantilla de una mazmorra instanciada y cuánto mide una parcela: el validador
     * los usa para rechazar plantillas que no casan con {@code bounds} o no caben.
     */
    public void useTemplates(java.util.function.Function<String, java.util.Optional<int[]>> sizeOf,
            int plotSpacing) {
        this.validator = new DungeonValidator(mobId -> MobsIntegration.resolveMob(mobId).isPresent(),
                world -> Bukkit.getWorld(world) != null, ItemsIntegration::exists, actionRegistry::knows,
                def -> def.instance() == null ? java.util.Optional.empty() : sizeOf.apply(def.instance().template()),
                plotSpacing);
    }

    /** La entrada a las instanciadas; sin ella, no se pueden jugar. */
    public void useInstances(InstanceGate gate) {
        this.instanceGate = gate;
    }

    /** Segundos que un desconectado conserva su sitio ({@code reconnect-seconds} de instances.yml). */
    public void useReconnectSeconds(java.util.function.IntSupplier seconds) {
        this.reconnectSeconds = seconds;
    }

    /** Se avisa cuando se desconecta el último presente de una corrida instanciada (para suspenderla). */
    public void onAllAway(java.util.function.Consumer<DungeonSession> listener) {
        this.allAway = listener;
    }

    /** Se avisa al suspender una corrida instanciada, ya fuera de las activas: guarda su registro. */
    public void onSuspended(java.util.function.Consumer<DungeonSession> listener) {
        this.suspended = listener;
    }

    /** Se avisa cuando cambia lo que se guarda de una instanciada (checkpoint, miembros, reintentos, vidas). */
    public void onSessionChanged(java.util.function.Consumer<DungeonSession> listener) {
        this.changed = listener;
    }

    private void changed(DungeonSession session) {
        if (session.placement() != null && session.state() == DungeonSessionState.RUNNING) {
            changed.accept(session);
        }
    }

    /** Se avisa al cerrarse una corrida instanciada, ya fuera de las activas: libera su parcela. */
    public void onSessionEnded(java.util.function.Consumer<DungeonSession> listener) {
        this.sessionEnded = listener;
    }

    public DungeonValidator getValidator() {
        return validator;
    }

    public DungeonPlayerStateManager getStateManager() {
        return stateManager;
    }

    public DungeonRankingManager getRankingManager() {
        return rankingManager;
    }

    public List<DungeonSession> sessionsOf(String dungeonId) {
        return activeSessions.values().stream().filter(s -> s.dungeonId().equalsIgnoreCase(dungeonId)).toList();
    }

    public Optional<DungeonSession> session(UUID sessionId) {
        return Optional.ofNullable(activeSessions.get(sessionId));
    }

    /** Un punto del YAML en el mundo: tal cual en sitio fijo, movido a la parcela en una instanciada. */
    public Location locate(DungeonSession session, DungeonPoint point) {
        return session.placement() == null ? point.toLocation() : session.placement().at(point);
    }

    /** Los límites de la mazmorra donde se juega esta corrida. */
    private DungeonBounds boxOf(DungeonSession session, DungeonDefinition definition) {
        return session.placement() == null || definition.bounds().isEmpty() ? definition.bounds()
                : session.placement().box(definition.bounds());
    }

    public Collection<DungeonSession> getActiveSessions() {
        return activeSessions.values();
    }

    private DungeonSession findSessionById(UUID sessionId) {
        return activeSessions.get(sessionId);
    }

    public Optional<DungeonSession> findSessionByEntity(UUID entityId) {
        return activeSessions.values().stream()
                .filter(session -> session.spawnedEntityIds().contains(entityId))
                .findFirst();
    }

    /** Los vivos del grupo contra el que pelea esa criatura; {@code null} si no es de ninguna corrida. */
    public Collection<Player> fightersOf(UUID entityId) {
        return findSessionByEntity(entityId).<Collection<Player>>map(this::alivePartyMembers).orElse(null);
    }

    public Optional<DungeonSession> findSessionByPlayer(UUID playerId) {
        return activeSessions.values().stream()
                .filter(session -> session.partyMemberIds().contains(playerId))
                .findFirst();
    }

    // ============ Entrada / cola ============

    public EnterResult tryEnter(Team team, DungeonDefinition definition, String difficultyId) {

        if (team.size() < definition.minPlayers()) {
            return EnterResult.PARTY_TOO_SMALL;
        }

        if (team.size() > definition.maxPlayers()) {
            return EnterResult.PARTY_TOO_LARGE;
        }

        DungeonDifficulty difficulty = definition.difficulty(difficultyId).orElse(null);
        if (difficulty == null) {
            return EnterResult.DIFFICULTY_NOT_FOUND;
        }

        if (!validator.playable(definition)) {
            plugin.getLogger().warning("✘ La mazmorra '" + definition.id()
                    + "' no se puede jugar todavía. Mira por qué con /dungeonadmin validate " + definition.id());
            return EnterResult.NOT_READY;
        }

        long now = clock.getAsLong();
        for (UUID memberId : team.members()) {

            long completedAt = stateManager.getOrLoad(memberId).getCompletedAt(definition.id());
            if (completedAt <= 0) {
                continue;
            }

            if (!definition.repeatable() || (definition.cooldownMillis() > 0
                    && now - completedAt < definition.cooldownMillis())) {
                return EnterResult.ON_COOLDOWN;
            }
        }

        if (definition.instanced()) {
            if (findSessionByPlayer(team.leaderId()).isPresent()) {
                return EnterResult.ALREADY_RUNNING;
            }
            if (instanceGate == null) {
                plugin.getLogger().warning("✘ La mazmorra '" + definition.id()
                        + "' es instanciada y el mundo de instancias no está disponible.");
                return EnterResult.NOT_READY;
            }
            return instanceGate.enter(team, definition, difficulty);
        }

        if (!sessionsOf(definition.id()).isEmpty()) {

            if (findSessionByPlayer(team.leaderId()).isPresent()) {
                return EnterResult.ALREADY_RUNNING;
            }

            Deque<QueueEntry> queue = waitingQueues.computeIfAbsent(definition.id().toLowerCase(),
                    key -> new ArrayDeque<>());

            // Repetir el comando no da dos turnos en la cola.
            if (queue.stream().noneMatch(entry -> entry.team().leaderId().equals(team.leaderId()))) {
                queue.add(new QueueEntry(team, difficultyId));
            }
            return EnterResult.OK_QUEUED;
        }

        startSession(definition, difficulty, team);
        return EnterResult.OK_STARTED;
    }

    private void startSession(DungeonDefinition definition, DungeonDifficulty difficulty, Team team) {

        // Solo quien está conectado: un miembro ausente contaba para el wipe sin poder morir.
        DungeonSession session = new DungeonSession(definition.id(), difficulty, team.members().stream()
                .filter(memberId -> Bukkit.getPlayer(memberId) != null).toList(), clock);
        activeSessions.put(session.id(), session);

        if (definition.checkpointPolicy().sharedLives() && !definition.checkpointPolicy().unlimitedRetries()) {
            session.setSharedLivesRemaining(definition.checkpointPolicy().maxRetries());
        }

        for (UUID memberId : session.partyMemberIds()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                session.rememberReturnLocation(player);
                ReturnPoint.save(player);
                player.teleport(definition.lobbyPoint().toLocation());
            }
        }

        fireDefinitionTrigger(definition, session, DungeonTrigger.DUNGEON_START, null, null);
        enterRoomAt(session, definition, 0);
    }

    /**
     * Arranca una corrida instanciada en una parcela ya construida. El grupo no pasa por el lobby: espera donde está
     * mientras se pega la parcela, y el punto de vuelta se guardó antes de empezar a pegar.
     *
     * @param members   quienes juegan; los desconectados no cuentan
     * @param roomIndex 0 al entrar; la sala del checkpoint al retomar
     */
    public DungeonSession startInstanced(DungeonDefinition definition, DungeonDifficulty difficulty,
            List<UUID> members, InstancePlacement placement, int roomIndex) {

        DungeonSession session = openInstanced(definition, difficulty, members, placement);
        if (roomIndex == 0) {
            fireDefinitionTrigger(definition, session, DungeonTrigger.DUNGEON_START, null, null);
        }
        enterRoomAt(session, definition, roomIndex);
        return session;
    }

    /**
     * Sigue una corrida suspendida en la sala del checkpoint, desde el principio de la sala, con los reintentos,
     * vidas, daño y tiempo que se guardaron. No vuelve a lanzar {@code DUNGEON_START}.
     */
    public DungeonSession resumeInstanced(DungeonDefinition definition, DungeonDifficulty difficulty,
            List<UUID> members, InstancePlacement placement, int roomIndex, int retriesUsed, int sharedLives,
            long elapsedMillis, Map<UUID, Double> damage) {

        DungeonSession session = openInstanced(definition, difficulty, members, placement);
        session.restore(retriesUsed, sharedLives, damage, elapsedMillis);
        enterRoomAt(session, definition, roomIndex);
        return session;
    }

    /** Los desconectados entran como ausentes: se suman al volver, como en la reconexión. */
    private DungeonSession openInstanced(DungeonDefinition definition, DungeonDifficulty difficulty,
            List<UUID> members, InstancePlacement placement) {

        DungeonSession session = new DungeonSession(definition.id(), difficulty, members, clock, placement);
        activeSessions.put(session.id(), session);
        if (!members.isEmpty()) {
            session.setLeader(members.get(0));
        }

        if (definition.checkpointPolicy().sharedLives() && !definition.checkpointPolicy().unlimitedRetries()) {
            session.setSharedLivesRemaining(definition.checkpointPolicy().maxRetries());
        }

        for (UUID memberId : members) {
            Player player = Bukkit.getPlayer(memberId);
            if (player == null) {
                session.markAway(memberId, clock.getAsLong());
            } else if (session.returnLocation(memberId) == null) {
                Location back = ReturnPoint.pending(player);
                session.rememberReturnLocation(memberId, back != null ? back : player.getLocation());
            }
        }
        return session;
    }

    /**
     * Guarda una instanciada para retomarla: fuera sus criaturas, los conectados a su punto de vuelta y deja de
     * estar activa. No programa tareas: se usa también al apagar el servidor.
     */
    public void suspend(DungeonSession session) {

        if (session.state() != DungeonSessionState.RUNNING || session.placement() == null) {
            return;
        }
        session.setState(DungeonSessionState.SUSPENDED);
        hideTimeBar(session);
        cleanupEntities(session);
        onlinePartyMembers(session).forEach(player -> sendBack(player, session));
        activeSessions.remove(session.id());
        suspended.accept(session);
    }

    /** Un clic en la parcela se compara con las coordenadas que escribió el YAML. */
    private static Map<String, String> inYamlCoordinates(DungeonSession session, Map<String, String> params) {

        if (session.placement() == null || !params.containsKey("x") || !params.containsKey("y")
                || !params.containsKey("z")) {
            return params;
        }

        try {
            int[] yaml = session.placement().toYaml(Integer.parseInt(params.get("x")),
                    Integer.parseInt(params.get("y")), Integer.parseInt(params.get("z")));
            Map<String, String> out = new HashMap<>(params);
            out.put("x", String.valueOf(yaml[0]));
            out.put("y", String.valueOf(yaml[1]));
            out.put("z", String.valueOf(yaml[2]));
            return out;
        } catch (NumberFormatException e) {
            return params;
        }
    }

    // ============ Salas ============

    private void enterRoomAt(DungeonSession session, DungeonDefinition definition, int roomIndex) {
        enterRoomAt(session, definition, roomIndex, 0);
    }

    /** @param delayMillis lo que espera el grupo en la entrada antes de que empiece la sala */
    private void enterRoomAt(DungeonSession session, DungeonDefinition definition, int roomIndex, long delayMillis) {

        Optional<DungeonRoom> roomOpt = definition.roomAt(roomIndex);

        if (roomOpt.isEmpty()) {
            completeSession(session, definition, DungeonSessionState.COMPLETED);
            return;
        }

        DungeonRoom room = roomOpt.get();
        session.enterRoom(roomIndex);
        session.setCheckpointRoomIndex(roomIndex);
        changed(session);

        Location entryLocation = locate(session, room.entryPoint());
        for (Player player : onlinePartyMembers(session)) {
            player.teleport(entryLocation);
        }

        if (delayMillis > 0) {
            session.delayRoomStart(clock.getAsLong() + delayMillis);
            showRetryCountdown(session);
        } else {
            startRoom(session, definition, room);
        }
    }

    /** Acciones de entrada, jefe y primera oleada. */
    private void startRoom(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        fireDefinitionTrigger(definition, session, DungeonTrigger.ROOM_ENTER, room, null);
        fireRoomTrigger(definition, session, room, DungeonTrigger.ROOM_ENTER, null);

        if (room.hasBoss() && !spawnBoss(session, definition, room)) {
            return;
        }

        if (!room.waves().isEmpty()) {
            startWave(session, definition, room, 0);
        } else {
            checkRoomCompletion(session, definition, room);
        }
    }

    /** @return false si el jefe no pudo aparecer: la corrida ya se cerró */
    private boolean spawnBoss(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        Optional<LivingEntity> boss = MobsIntegration.spawnMob(room.bossMobId(), spawnSpot(session, definition, room));

        if (boss.isEmpty()) {
            abortBroken(session, definition, room, "el jefe '" + room.bossMobId() + "'");
            return false;
        }

        prepare(boss.get(), session);
        session.trackBoss(boss.get().getUniqueId());

        fireDefinitionTrigger(definition, session, DungeonTrigger.BOSS_SPAWN, room, null);
        fireRoomTrigger(definition, session, room, DungeonTrigger.BOSS_SPAWN, null);
        return true;
    }

    /**
     * Las criaturas no aparecieron (otro plugin lo impide, o el mob se borró a media corrida). Darlo por superado
     * regalaría el botín y seguir esperando encerraría al grupo: se cierra sin premio ni enfriamiento.
     */
    private void abortBroken(DungeonSession session, DungeonDefinition definition, DungeonRoom room, String what) {

        plugin.getLogger().warning("✘ Mazmorra '" + definition.id() + "', sala '" + room.id() + "': no pudo aparecer "
                + what + ". Corrida cerrada sin botín.");
        onlinePartyMembers(session).forEach(player -> lang.send(player, "engine.broken"));
        abandon(session, definition);
    }

    private Location spawnSpot(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {
        return SpawnSpots.near(locate(session, room.entryPoint()), boxOf(session, definition),
                ThreadLocalRandom.current());
    }

    /** La oleada {@code waveIndex}, ya o cuando pase su {@code delay-before}. */
    private void startWave(DungeonSession session, DungeonDefinition definition, DungeonRoom room, int waveIndex) {

        long delay = waveIndex < room.waves().size() ? room.waves().get(waveIndex).delayBeforeMillis() : 0;

        if (delay > 0) {
            session.scheduleWave(waveIndex, clock.getAsLong() + delay);
        } else {
            spawnWave(session, definition, room, waveIndex);
        }
    }

    private void spawnWave(DungeonSession session, DungeonDefinition definition, DungeonRoom room, int waveIndex) {

        if (waveIndex >= room.waves().size()) {
            checkRoomCompletion(session, definition, room);
            return;
        }

        var wave = room.waves().get(waveIndex);

        int spawned = 0;
        for (var waveMob : wave.mobs()) {
            for (int i = 0; i < waveMob.amount(); i++) {

                Optional<org.bukkit.entity.LivingEntity> entity = MobsIntegration.spawnMob(waveMob.mobId(),
                        spawnSpot(session, definition, room));

                if (entity.isPresent()) {
                    prepare(entity.get(), session);
                    session.trackWaveEntity(entity.get().getUniqueId());
                    spawned++;
                }
            }
        }

        if (spawned == 0) {
            if (wave.mobs().isEmpty()) {
                startWave(session, definition, room, waveIndex + 1);
            } else {
                abortBroken(session, definition, room, "ninguna criatura de la oleada '" + wave.id() + "'");
            }
            return;
        }

        session.startWave(waveIndex, spawned);

        fireDefinitionTrigger(definition, session, DungeonTrigger.WAVE_START, room, null);
        fireRoomTrigger(definition, session, room, DungeonTrigger.WAVE_START, null);
    }

    /** El juego borra a los monstruos lejos de todos: sin esto, la oleada se quedaría sin terminar. */
    private void prepare(LivingEntity entity, DungeonSession session) {
        entity.setRemoveWhenFarAway(false);
        applyDifficultyHealth(entity, session);
    }

    private void applyDifficultyHealth(LivingEntity entity, DungeonSession session) {

        DungeonDifficulty difficulty = session.difficulty();
        if (difficulty.healthMultiplier() == 1.0) {
            return;
        }

        AttributeInstance attribute = entity.getAttribute(Attribute.MAX_HEALTH);
        if (attribute == null) {
            return;
        }

        double wanted = attribute.getValue() * difficulty.healthMultiplier();
        attribute.setBaseValue(attribute.getBaseValue() * difficulty.healthMultiplier());
        entity.setHealth(attribute.getValue());
        // El juego no pasa de cierta vida (1024 de fábrica): lo que falte se lo quita al daño.
        session.toughness(entity.getUniqueId(), wanted / attribute.getValue());
    }

    /** Entre cuánto se divide el daño que recibe una criatura de una corrida. */
    public double toughness(UUID entityId) {
        return findSessionByEntity(entityId).map(session -> session.toughness(entityId)).orElse(1.0);
    }

    /** Multiplicador de daño de dificultad para el daño que un mob de esta sesión inflige a un jugador. */
    public double outgoingDamageMultiplier(UUID entityId) {
        return findSessionByEntity(entityId).map(session -> session.difficulty().damageMultiplier()).orElse(1.0);
    }

    public void onMobDeath(UUID entityId) {

        Optional<DungeonSession> sessionOpt = findSessionByEntity(entityId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        DungeonSession session = sessionOpt.get();
        session.untrackEntity(entityId);

        DungeonDefinition definition = dungeonManager.get(session.dungeonId()).orElse(null);
        if (definition == null) {
            return;
        }

        Optional<DungeonRoom> roomOpt = definition.roomAt(session.currentRoomIndex());
        if (roomOpt.isEmpty()) {
            return;
        }

        DungeonRoom room = roomOpt.get();

        if (session.removeWaveEntity(entityId)) {

            session.decrementWaveMobsRemaining();

            if (session.waveMobsRemaining() == 0) {
                fireDefinitionTrigger(definition, session, DungeonTrigger.WAVE_CLEAR, room, null);
                fireRoomTrigger(definition, session, room, DungeonTrigger.WAVE_CLEAR, null);
                startWave(session, definition, room, session.activeWaveIndex() + 1);
            }

            return;
        }

        if (session.isBoss(entityId)) {
            fireDefinitionTrigger(definition, session, DungeonTrigger.BOSS_DEFEATED, room, null);
            fireRoomTrigger(definition, session, room, DungeonTrigger.BOSS_DEFEATED, null);
        }

        checkRoomCompletion(session, definition, room);
    }

    // ============ Objetivos ============

    public void progressObjective(DungeonSession session, DungeonDefinition definition, DungeonObjectiveType type,
            Map<String, String> eventParams, int amount) {

        Optional<DungeonRoom> roomOpt = definition.roomAt(session.currentRoomIndex());
        if (roomOpt.isEmpty()) {
            return;
        }

        eventParams = inYamlCoordinates(session, eventParams);
        DungeonRoom room = roomOpt.get();
        List<DungeonObjective> objectives = room.objectives();

        for (int i = 0; i < objectives.size(); i++) {

            DungeonObjective objective = objectives.get(i);

            if (objective.type() != type || !matchesParams(objective, eventParams)) {
                continue;
            }

            session.addObjectiveProgress(i, amount);
        }

        checkRoomCompletion(session, definition, room);
    }

    private boolean matchesParams(DungeonObjective objective, Map<String, String> eventParams) {

        // Un mecanismo sin coordenadas vale en cualquier sitio, pero tiene que ser algo que se accione:
        // antes contaba un clic derecho en la pared.
        if (objective.type() == DungeonObjectiveType.ACTIVATE_MECHANISM && !objective.hasCoordinates()
                && "false".equals(eventParams.get("interactable"))) {
            return false;
        }

        for (var entry : objective.params().entrySet()) {

            if (entry.getKey().equals("amount") || entry.getKey().equals("description")) {
                continue;
            }

            String expected = entry.getValue();
            String actual = eventParams.get(entry.getKey());

            if (actual != null && !actual.equalsIgnoreCase(expected)) {
                return false;
            }
        }

        return true;
    }

    private void checkRoomCompletion(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        if (session.waitingToStart() || !session.currentRoomEntityIds().isEmpty() || session.pendingWaveIndex() >= 0
                || clock.getAsLong() - session.roomEnteredAtMillis() < room.stayMillis()) {
            return;
        }

        List<DungeonObjective> objectives = room.objectives();

        for (int i = 0; i < objectives.size(); i++) {
            if (session.getObjectiveProgress(i) < objectives.get(i).amount()) {
                return;
            }
        }

        fireDefinitionTrigger(definition, session, DungeonTrigger.ROOM_CLEAR, room, null);
        fireRoomTrigger(definition, session, room, DungeonTrigger.ROOM_CLEAR, null);

        if (definition.isLastRoom(session.currentRoomIndex())) {
            completeSession(session, definition, DungeonSessionState.COMPLETED);
        } else {
            enterRoomAt(session, definition, session.currentRoomIndex() + 1);
        }
    }

    // ============ Muerte / revivir / wipe ============

    public void onPlayerDeath(Player player, DungeonSession session, DungeonDefinition definition) {

        session.markDead(player.getUniqueId());
        fireDefinitionTrigger(definition, session, DungeonTrigger.PLAYER_DEATH, null, player);

        var policy = definition.checkpointPolicy();

        if (policy.sharedLives() && session.sharedLivesRemaining() >= 0) {

            session.decrementSharedLives();
            changed(session);

            if (session.sharedLivesRemaining() <= 0) {
                completeSession(session, definition, DungeonSessionState.FAILED);
                return;
            }
        }

        if (session.isFullyWiped()) {
            handleWipe(session, definition);
        }
    }

    /** Revive a un caído sin mirar el modo: para el motor y otros addons. Los jugadores, por {@link #reviveBy}. */
    public boolean revive(DungeonSession session, DungeonDefinition definition, UUID targetId) {

        if (!session.deadPlayers().contains(targetId)) {
            return false;
        }

        session.markRevived(targetId);

        Player target = Bukkit.getPlayer(targetId);
        if (target != null) {
            target.spigot().respawn();
            definition.roomAt(session.currentRoomIndex())
                    .ifPresent(room -> target.teleport(locate(session, room.entryPoint())));
            fireDefinitionTrigger(definition, session, DungeonTrigger.PLAYER_REVIVE, null, target);
        }

        return true;
    }

    public enum ReviveResult {
        OK,
        NOT_DEAD,
        NOT_ALLOWED,
        RESCUER_DEAD,
        NEEDS_ITEM
    }

    /** Un jugador levanta a otro con el comando: manda el modo de revivir de la mazmorra. */
    public ReviveResult reviveBy(Player rescuer, Player target, DungeonSession session, DungeonDefinition definition) {

        if (!session.isAlive(rescuer.getUniqueId())) {
            return ReviveResult.RESCUER_DEAD;
        }
        if (!session.deadPlayers().contains(target.getUniqueId())) {
            return ReviveResult.NOT_DEAD;
        }

        ReviveMode mode = definition.reviveConfig().mode();
        if (mode != ReviveMode.BY_TEAMMATE && mode != ReviveMode.WITH_ITEM) {
            return ReviveResult.NOT_ALLOWED;
        }

        // Con el ítem mal escrito nadie podría pagar: se revive sin gastar y /dungeonadmin validate lo avisa.
        Material cost = mode == ReviveMode.WITH_ITEM ? definition.reviveConfig().material() : null;
        if (cost != null && !takeOne(rescuer, cost)) {
            return ReviveResult.NEEDS_ITEM;
        }

        revive(session, definition, target.getUniqueId());
        return ReviveResult.OK;
    }

    /** Solo ítems corrientes: uno con nombre o datos propios (de RPGRoll-Items, una llave) no se gasta en esto. */
    private static boolean takeOne(Player player, Material material) {

        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material && !stack.hasItemMeta()) {
                stack.setAmount(stack.getAmount() - 1);
                return true;
            }
        }

        return false;
    }

    private void handleWipe(DungeonSession session, DungeonDefinition definition) {

        var policy = definition.checkpointPolicy();

        // Si las vidas son compartidas, maxRetries ya se consume como pool de
        // vidas en onPlayerDeath (una FAILED ahí corta antes de llegar acá) —
        // este chequeo de reintentos es la variante "sin vida compartida".
        if (!policy.sharedLives() && !policy.unlimitedRetries() && session.retriesUsed() >= policy.maxRetries()) {
            completeSession(session, definition, DungeonSessionState.FAILED);
            return;
        }

        session.incrementRetries();

        int targetRoomIndex = switch (policy.mode()) {
            case RESTART_DUNGEON -> 0;
            case RESTART_ROOM -> session.currentRoomIndex();
            case REVIVE_AT_CHECKPOINT -> session.checkpointRoomIndex();
        };

        for (UUID memberId : session.deadPlayers()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                player.spigot().respawn();
            }
        }
        session.deadPlayers().clear();

        for (Player player : onlinePartyMembers(session)) {
            player.setHealth(Optional.ofNullable(player.getAttribute(Attribute.MAX_HEALTH))
                    .map(AttributeInstance::getValue).orElse(20.0));
        }

        // Los mobs del intento anterior se van: si no, se sumaban a los del nuevo en cada reintento.
        cleanupEntities(session);
        enterRoomAt(session, definition, targetRoomIndex, policy.retryDelayMillis());
    }

    // ============ Cierre ============

    /**
     * Quien se desconecta sale de la corrida y vuelve a donde estaba. Antes seguía contando como
     * vivo: con él fuera, el resto moría y la sala no se reiniciaba nunca.
     */
    public void leave(Player player, DungeonSession session, DungeonDefinition definition) {

        sendBack(player, session);
        BossBar bar = timeBars.get(session.id());
        if (bar != null) {
            player.hideBossBar(bar);
        }
        session.removeMember(player.getUniqueId());
        afterSomeoneWent(session, definition);
    }

    /** Quien se fue era el último que jugaba, o el único que seguía en pie. */
    private void afterSomeoneWent(DungeonSession session, DungeonDefinition definition) {

        changed(session);

        if (session.partyMemberIds().isEmpty()) {
            abandon(session, definition);
        } else if (session.allAway()) {
            if (session.placement() != null) {
                allAway.accept(session);
            }
        } else if (session.isFullyWiped()) {
            handleWipe(session, definition);
        }
    }

    // ============ Reconexión (D17) ============

    /**
     * Se desconecta: conserva su sitio {@code reconnect-seconds}. Con el último presente, una instanciada se
     * suspende; una de sitio fijo espera el plazo y se abandona.
     */
    public void onQuit(Player player) {

        DungeonSession session = findSessionByPlayer(player.getUniqueId()).orElse(null);
        DungeonDefinition definition = session == null ? null : dungeonManager.get(session.dungeonId()).orElse(null);
        if (session == null || definition == null) {
            return;
        }

        session.markAway(player.getUniqueId(), clock.getAsLong());
        afterSomeoneWent(session, definition);
    }

    /** Vuelve a tiempo: a la sala en curso, o a la del checkpoint si había caído. */
    public void onRejoin(Player player) {

        UUID playerId = player.getUniqueId();
        DungeonSession session = findSessionByPlayer(playerId).orElse(null);
        DungeonDefinition definition = session == null ? null : dungeonManager.get(session.dungeonId()).orElse(null);
        if (session == null || definition == null || !session.isAway(playerId)) {
            return;
        }

        session.markBack(playerId);
        if (session.returnLocation(playerId) == null) {
            Location back = ReturnPoint.pending(player);
            if (back != null) {
                session.rememberReturnLocation(playerId, back);
            }
        }
        int roomIndex = session.currentRoomIndex();
        if (session.deadPlayers().contains(playerId)) {
            session.markRevived(playerId);
            roomIndex = session.checkpointRoomIndex();
        }
        definition.roomAt(roomIndex).ifPresent(room -> player.teleport(locate(session, room.entryPoint())));
    }

    // ============ Temporizador y reinicio ============

    /** Con {@code time-limit}, al vencer la corrida es una derrota; mientras, la barra muestra lo que queda. */
    private void tickTimeLimit(DungeonSession session, DungeonDefinition definition) {

        long limit = definition.instance() == null ? 0 : definition.instance().timeLimitMillis();
        if (limit <= 0 || session.placement() == null) {
            return;
        }

        long remaining = limit - session.elapsedMillis();
        if (remaining <= 0) {
            onlinePartyMembers(session).forEach(player -> lang.send(player, "engine.instance.time_up"));
            completeSession(session, definition, DungeonSessionState.FAILED);
            return;
        }

        long seconds = (remaining + 999) / 1000;
        Component name = lang.component("engine.instance.time_left", "time",
                String.format("%d:%02d", seconds / 60, seconds % 60));
        float progress = Math.max(0f, Math.min(1f, (float) remaining / limit));
        BossBar bar = timeBars.computeIfAbsent(session.id(),
                id -> BossBar.bossBar(name, progress, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS));
        bar.name(name);
        bar.progress(progress);
        onlinePartyMembers(session).forEach(player -> player.showBossBar(bar));
    }

    private void hideTimeBar(DungeonSession session) {
        BossBar bar = timeBars.remove(session.id());
        if (bar == null) {
            return;
        }
        for (UUID memberId : session.partyMemberIds()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                player.hideBossBar(bar);
            }
        }
    }

    /** El líder reinicia: fuera las criaturas y quieta hasta que se vuelva a pegar la parcela. */
    public void pauseForRestart(DungeonSession session) {
        cleanupEntities(session);
        session.setPaused(true);
    }

    /** Ya pegada: de vuelta a la primera sala, sin gastar reintentos, con los caídos en pie. */
    public void restartFromStart(DungeonSession session) {

        session.setPaused(false);
        DungeonDefinition definition = dungeonManager.get(session.dungeonId()).orElse(null);
        if (definition == null || session.state() != DungeonSessionState.RUNNING) {
            return;
        }
        for (UUID deadId : List.copyOf(session.deadPlayers())) {
            session.markRevived(deadId);
            Player player = Bukkit.getPlayer(deadId);
            if (player != null) {
                player.spigot().respawn();
            }
        }
        enterRoomAt(session, definition, 0);
    }

    /** A quien se le acabó el plazo sale como con {@code leave}; su punto de vuelta le espera al entrar. */
    private void tickAway(DungeonSession session, DungeonDefinition definition) {

        long limit = reconnectSeconds.getAsInt() * 1000L;
        for (UUID memberId : List.copyOf(session.partyMemberIds())) {
            if (session.isAway(memberId) && clock.getAsLong() - session.awaySince(memberId) >= limit) {
                session.removeMember(memberId);
                if (session.state() == DungeonSessionState.RUNNING) {
                    afterSomeoneWent(session, definition);
                }
            }
        }
    }

    public void abandon(DungeonSession session, DungeonDefinition definition) {
        completeSession(session, definition, DungeonSessionState.ABANDONED);
    }

    private void completeSession(DungeonSession session, DungeonDefinition definition, DungeonSessionState result) {

        // Una sesión se cierra una sola vez: si el jefe muere en el mismo tick en que alguien la
        // abandona, la segunda llamada repartía otra vez el botín y las marcas de completada.
        if (session.state() != DungeonSessionState.RUNNING) {
            return;
        }

        session.setState(result);

        DungeonTrigger trigger = switch (result) {
            case COMPLETED -> DungeonTrigger.DUNGEON_COMPLETE;
            case FAILED -> DungeonTrigger.DUNGEON_FAIL;
            case ABANDONED -> DungeonTrigger.DUNGEON_ABANDON;
            case RUNNING, SUSPENDED -> null;
        };

        if (trigger != null) {
            fireDefinitionTrigger(definition, session, trigger, null, null);
        }

        cleanupEntities(session);
        hideTimeBar(session);

        if (result == DungeonSessionState.COMPLETED) {
            grantLoot(definition, session);
            long now = clock.getAsLong();
            List<String> names = new ArrayList<>();

            for (UUID memberId : session.partyMemberIds()) {
                var state = stateManager.getOrLoad(memberId);
                state.markCompleted(definition.id(), now);
                stateManager.save(memberId);

                Player player = Bukkit.getPlayer(memberId);
                names.add(player != null ? player.getName() : memberId.toString());
            }

            rankingManager.recordRun(new DungeonRunResult(definition.id(), session.difficulty().id(), names, now,
                    now - session.startedAtMillis(), session.deathCount(), session.totalDamage()));
        }

        for (UUID memberId : session.partyMemberIds()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                sendBack(player, session);
            }
        }

        activeSessions.remove(session.id());
        if (session.placement() != null) {
            sessionEnded.accept(session);
        } else {
            promoteNextQueued(definition);
        }
    }

    /** Si no se puede mover (está en la pantalla de muerte), el punto guardado espera a que reaparezca. */
    private void sendBack(Player player, DungeonSession session) {

        if (session.difficulty().hasModifier(DungeonModifierType.CONSTANT_RAIN)) {
            player.resetPlayerWeather();
        }

        Location returnLocation = session.returnLocation(player.getUniqueId());
        if (returnLocation == null) {
            returnLocation = ReturnPoint.pending(player);
        }
        if (returnLocation != null && player.teleport(returnLocation)) {
            ReturnPoint.clear(player);
        }
    }

    /**
     * El servidor se apaga: todos vuelven a donde estaban y las criaturas se van. Sin acciones ni cola: con el
     * plugin ya deshabilitado no se pueden programar tareas.
     */
    public void shutdown() {

        waitingQueues.clear();

        for (DungeonSession session : List.copyOf(activeSessions.values())) {
            if (session.placement() != null) {
                suspend(session);
                continue;
            }
            session.setState(DungeonSessionState.ABANDONED);
            cleanupEntities(session);
            onlinePartyMembers(session).forEach(player -> sendBack(player, session));
        }

        activeSessions.clear();
    }

    private void promoteNextQueued(DungeonDefinition definition) {

        Deque<QueueEntry> queue = waitingQueues.get(definition.id().toLowerCase());
        if (queue == null) {
            return;
        }

        // Quien esperaba pudo desconectarse o entrar a otra mazmorra: su turno pasa al siguiente.
        QueueEntry next;
        do {
            next = queue.poll();
        } while (next != null && !isReady(next.team()));

        if (next == null) {
            return;
        }

        DungeonDifficulty difficulty = definition.difficulty(next.difficultyId())
                .orElse(definition.difficulties().get(0));

        for (UUID memberId : next.team().members()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                player.sendMessage(ComponentUtils.parse(lang.raw("engine.queue.your_turn"))
                        .append(ComponentUtils.parse(definition.displayName()))
                        .append(Component.text("!", NamedTextColor.GREEN)));
            }
        }

        startSession(definition, difficulty, next.team());
    }

    private boolean isReady(Team team) {
        return Bukkit.getPlayer(team.leaderId()) != null
                && team.members().stream().noneMatch(memberId -> findSessionByPlayer(memberId).isPresent());
    }

    private void cleanupEntities(DungeonSession session) {

        for (UUID entityId : List.copyOf(session.spawnedEntityIds())) {
            var entity = Bukkit.getEntity(entityId);
            if (entity != null) {
                entity.remove();
            }
        }

        session.spawnedEntityIds().clear();
        session.currentRoomEntityIds().clear();
    }

    // ============ Loot ============

    private void grantLoot(DungeonDefinition definition, DungeonSession session) {

        if (definition.loot().isEmpty()) {
            return;
        }

        List<Player> online = onlinePartyMembers(session);
        if (online.isEmpty()) {
            return;
        }

        double multiplier = session.difficulty().lootMultiplier();

        for (DungeonLootEntry entry : definition.loot()) {

            if (entry.scope() == LootScope.PER_PLAYER) {
                online.forEach(player -> rollAndGrant(entry, player, multiplier));
                continue;
            }

            if (entry.scope() == LootScope.PER_CONTRIBUTION && !session.damageContribution().isEmpty()) {
                session.damageContribution().entrySet().stream()
                        .max(Comparator.comparingDouble(Map.Entry::getValue))
                        .map(Map.Entry::getKey)
                        .map(Bukkit::getPlayer)
                        .ifPresentOrElse(player -> rollAndGrant(entry, player, multiplier),
                                () -> rollAndGrant(entry, online.get(0), multiplier));
                continue;
            }

            rollAndGrant(entry, online.get(0), multiplier);
        }
    }

    /**
     * Una recompensa que falla (un ítem de otro plugin, un comando mal escrito) se salta y se avisa en consola:
     * si la excepción subiera, la corrida no se cerraría y el grupo quedaría encerrado en la última sala.
     */
    private void rollAndGrant(DungeonLootEntry entry, Player player, double multiplier) {
        try {
            grant(entry, player, multiplier);
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().warning("✘ No se pudo dar la recompensa " + entry.type() + " '" + entry.reference()
                    + "' a " + (player != null ? player.getName() : "?") + ": " + e);
        }
    }

    private void grant(DungeonLootEntry entry, Player player, double multiplier) {

        if (player == null || Math.random() * 100 >= LootScaling.chance(entry, multiplier)) {
            return;
        }

        int rolled = entry.amountMin() == entry.amountMax()
                ? entry.amountMin()
                : entry.amountMin() + (int) (Math.random() * (entry.amountMax() - entry.amountMin() + 1));
        int amount = LootScaling.amount(entry, rolled, multiplier);

        switch (entry.type()) {
            case ITEM -> ItemsIntegration.giveItem(player, entry.reference(), amount);
            case MONEY -> giveMoney(player, amount);
            case EXPERIENCE -> player.giveExp(amount);
            case COMMAND -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    entry.reference().replace("{player}", player.getName()));
            case QUEST -> QuestsIntegration.startQuest(player, entry.reference());
        }
    }

    /** Por la Lib: nombrar aquí la clase Economy rompe el reparto en servidores sin Vault. */
    private void giveMoney(Player player, double amount) {
        if (VaultEconomy.isAvailable()) {
            VaultDeposit.deposit(player, amount);
        }
    }

    // ============ Triggers ============

    private void fireDefinitionTrigger(DungeonDefinition definition, DungeonSession session, DungeonTrigger trigger,
            DungeonRoom room, Player target) {

        List<DungeonAction> actions = definition.actionsFor(trigger);
        if (actions.isEmpty()) {
            return;
        }

        actionRegistry.executeAll(actions,
                new DungeonActionContext(definition, session.id(), onlinePartyMembers(session), target, room,
                        room == null ? null : locate(session, room.entryPoint())));
    }

    private void fireRoomTrigger(DungeonDefinition definition, DungeonSession session, DungeonRoom room,
            DungeonTrigger trigger, Player target) {

        List<DungeonAction> actions = room.eventsFor(trigger);
        if (actions.isEmpty()) {
            return;
        }

        actionRegistry.executeAll(actions,
                new DungeonActionContext(definition, session.id(), onlinePartyMembers(session), target, room,
                        room == null ? null : locate(session, room.entryPoint())));
    }

    // ============ Helpers ============

    private List<Player> onlinePartyMembers(DungeonSession session) {

        List<Player> players = new ArrayList<>();

        for (UUID memberId : session.presentMembers()) {
            Player player = Bukkit.getPlayer(memberId);
            if (player != null) {
                players.add(player);
            }
        }

        return players;
    }

    private List<Player> alivePartyMembers(DungeonSession session) {
        return onlinePartyMembers(session).stream().filter(player -> session.isAlive(player.getUniqueId())).toList();
    }

    /** Llamado periódicamente por {@code DungeonSessionTask} — timers de sala/oleada y objetivos por tiempo. */
    public void tick() {

        for (DungeonSession session : List.copyOf(activeSessions.values())) {

            DungeonDefinition definition = dungeonManager.get(session.dungeonId()).orElse(null);
            if (definition == null) {
                continue;
            }

            Optional<DungeonRoom> roomOpt = definition.roomAt(session.currentRoomIndex());
            if (roomOpt.isEmpty()) {
                continue;
            }

            DungeonRoom room = roomOpt.get();
            if (session.paused()) {
                continue;
            }

            tickAway(session, definition);
            tickTimeLimit(session, definition);
            if (session.state() != DungeonSessionState.RUNNING) {
                continue;
            }

            // Cada paso puede cerrar la corrida o cambiar de sala: lo que sigue ya no vale para esta.
            int roomIndex = session.currentRoomIndex();
            tickRetryDelay(session, definition, room);
            List<Runnable> steps = List.of(
                    () -> tickTimeObjectives(session, definition, room),
                    () -> tickStay(session, definition, room),
                    () -> tickPendingWave(session, definition, room),
                    () -> tickWaveTimeout(session, definition, room),
                    () -> tickRevive(session, definition),
                    () -> tickBounds(session, definition, room),
                    () -> applyModifierTicks(session));

            for (Runnable step : steps) {
                if (session.state() == DungeonSessionState.RUNNING && session.currentRoomIndex() == roomIndex) {
                    step.run();
                }
            }
        }
    }

    /** Tras caer el grupo: avisa de cuánto queda y, al acabar el respiro, la sala vuelve a empezar. */
    private void tickRetryDelay(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        if (!session.waitingToStart()) {
            return;
        }

        if (clock.getAsLong() < session.roomStartsAtMillis()) {
            showRetryCountdown(session);
            return;
        }

        session.markRoomStarted();
        startRoom(session, definition, room);
    }

    private void showRetryCountdown(DungeonSession session) {
        long left = session.roomStartsAtMillis() - clock.getAsLong();
        Component notice = lang.component("engine.retry", "seconds", (left + 999) / 1000);
        onlinePartyMembers(session).forEach(player -> player.sendActionBar(notice));
    }

    private void tickTimeObjectives(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        boolean hasTimeObjective = room.objectives().stream()
                .anyMatch(o -> o.type() == DungeonObjectiveType.SURVIVE_TIME
                        || o.type() == DungeonObjectiveType.RESIST_TIME);

        if (session.waitingToStart() || !hasTimeObjective || session.isFullyWiped() || session.presentMembers().isEmpty()) {
            return;
        }

        progressObjective(session, definition, DungeonObjectiveType.SURVIVE_TIME, Map.of(), 1);
        progressObjective(session, definition, DungeonObjectiveType.RESIST_TIME, Map.of(), 1);
    }

    /** Salas sin nada que hacer (descanso, tesoro...): avisa de cuánto queda y pasa a la siguiente. */
    private void tickStay(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        if (session.waitingToStart() || room.stayMillis() <= 0) {
            return;
        }

        long left = room.stayMillis() - (clock.getAsLong() - session.roomEnteredAtMillis());

        if (left > 0) {
            Component notice = lang.component("engine.stay", "seconds", (left + 999) / 1000);
            onlinePartyMembers(session).forEach(player -> player.sendActionBar(notice));
            return;
        }

        checkRoomCompletion(session, definition, room);
    }

    private void tickPendingWave(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        int waveIndex = session.pendingWaveIndex();

        if (waveIndex >= 0 && clock.getAsLong() >= session.pendingWaveAtMillis()) {
            session.clearPendingWave();
            spawnWave(session, definition, room, waveIndex);
        }
    }

    private void tickWaveTimeout(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        // Sin criaturas vivas la oleada ya está superada: su límite no puede seguir contando.
        if (session.activeWaveIndex() < 0 || session.activeWaveIndex() >= room.waves().size()
                || session.waveMobsRemaining() == 0) {
            return;
        }

        var wave = room.waves().get(session.activeWaveIndex());
        if (wave.timeLimitMillis() <= 0) {
            return;
        }

        long limit = session.difficulty().hasModifier(DungeonModifierType.REDUCED_TIME_LIMIT)
                ? wave.timeLimitMillis() / 2
                : wave.timeLimitMillis();

        if (clock.getAsLong() - session.waveStartedAtMillis() > limit) {
            handleWipe(session, definition);
        }
    }

    private void tickRevive(DungeonSession session, DungeonDefinition definition) {

        ReviveMode mode = definition.reviveConfig().mode();
        if (mode != ReviveMode.AFTER_TIMER && mode != ReviveMode.AUTO) {
            return;
        }

        long timerMillis = mode == ReviveMode.AUTO ? 0 : definition.reviveConfig().reviveTimerMillis();

        for (UUID deadId : List.copyOf(session.deadPlayers())) {
            if (clock.getAsLong() - session.deathTimestamp(deadId) >= timerMillis) {
                revive(session, definition, deadId);
            }
        }
    }

    /** Quien sale andando vuelve a la entrada de la sala, y la criatura que se escapa, cerca de ella. Si alguna sala queda fuera, los límites están sin repasar. */
    private void tickBounds(DungeonSession session, DungeonDefinition definition, DungeonRoom room) {

        if (definition.bounds().isEmpty() || !definition.rooms().stream()
                .allMatch(each -> definition.bounds().containsBlock(each.entryPoint()))) {
            return;
        }

        DungeonBounds box = boxOf(session, definition);
        for (Player player : alivePartyMembers(session)) {
            if (!box.containsBlock(DungeonPoint.fromLocation(player.getLocation()))) {
                player.teleport(locate(session, room.entryPoint()));
                lang.send(player, "engine.out_of_bounds");
            }
        }
        // Una criatura que salió (la empujaron, saltó, la siguieron) dejaría la sala sin terminar.
        for (UUID id : List.copyOf(session.spawnedEntityIds())) {
            if (Bukkit.getEntity(id) instanceof LivingEntity stray && !stray.isDead()
                    && !box.containsBlock(DungeonPoint.fromLocation(stray.getLocation()))) {
                stray.teleport(spawnSpot(session, definition, room));
            }
        }
    }

    private void applyModifierTicks(DungeonSession session) {

        boolean darkness = session.difficulty().hasModifier(DungeonModifierType.PERMANENT_DARKNESS);
        boolean rain = session.difficulty().hasModifier(DungeonModifierType.CONSTANT_RAIN);

        for (Player player : alivePartyMembers(session)) {
            if (darkness) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, false));
            }
            if (rain) {
                player.setPlayerWeather(WeatherType.DOWNFALL);
            }
        }
    }

}
