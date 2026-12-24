package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonDifficulty;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Estado en memoria de una corrida en curso. No persiste — si el server
 * se reinicia a mitad de una corrida, se pierde (aceptable: el grupo
 * vuelve a entrar y arranca de cero, el cooldown/ranking de corridas ya
 * completadas sí persiste vía {@code DungeonPlayerStateManager}/
 * {@code DungeonRankingManager}).
 */
public class DungeonSession {

    private final UUID id = UUID.randomUUID();
    private final String dungeonId;
    private final DungeonDifficulty difficulty;
    private final List<UUID> partyMemberIds;
    private final Map<UUID, Location> returnLocations = new LinkedHashMap<>();
    private long startedAtMillis;
    /** Nula en sitio fijo. */
    private final InstancePlacement placement;

    private DungeonSessionState state = DungeonSessionState.RUNNING;
    private int currentRoomIndex = 0;
    private int checkpointRoomIndex = 0;
    private int retriesUsed = 0;
    private long roomEnteredAtMillis;

    private int activeWaveIndex = -1;
    private long waveStartedAtMillis;
    private int waveMobsRemaining = 0;

    /** Cuándo vuelve a empezar la sala tras caer el grupo; 0 = ya empezó. */
    private long roomStartsAtMillis;

    private int pendingWaveIndex = -1;
    private long pendingWaveAtMillis;
    private final Set<UUID> waveEntityIds = new HashSet<>();
    private UUID bossEntityId;

    private final Map<UUID, Double> toughness = new HashMap<>();
    private final Set<UUID> spawnedEntityIds = new HashSet<>();
    private final Set<UUID> currentRoomEntityIds = new HashSet<>();
    private final Map<Integer, Integer> objectiveProgress = new HashMap<>();
    private final Map<UUID, Double> damageContribution = new HashMap<>();
    private final Set<UUID> deadPlayers = new HashSet<>();
    private final Map<UUID, Long> deathTimestamps = new HashMap<>();
    /** Desconectados que conservan su sitio, con la hora en que se fueron. */
    private final Map<UUID, Long> awaySince = new LinkedHashMap<>();
    private UUID leaderId;
    /** Se está volviendo a pegar su parcela: el latido no la toca. */
    private boolean paused;
    private int deathCount = 0;
    private int sharedLivesRemaining = -1;

    private final LongSupplier clock;

    public DungeonSession(String dungeonId, DungeonDifficulty difficulty, List<UUID> partyMemberIds) {
        this(dungeonId, difficulty, partyMemberIds, System::currentTimeMillis);
    }

    /** {@code clock} en milisegundos: las pruebas lo adelantan a mano. */
    DungeonSession(String dungeonId, DungeonDifficulty difficulty, List<UUID> partyMemberIds, LongSupplier clock) {
        this(dungeonId, difficulty, partyMemberIds, clock, null);
    }

    DungeonSession(String dungeonId, DungeonDifficulty difficulty, List<UUID> partyMemberIds, LongSupplier clock,
            InstancePlacement placement) {
        this.placement = placement;
        this.clock = clock;
        this.dungeonId = dungeonId;
        this.difficulty = difficulty;
        this.partyMemberIds = new ArrayList<>(partyMemberIds);
        this.startedAtMillis = clock.getAsLong();
        this.roomEnteredAtMillis = startedAtMillis;
    }

    public UUID id() {
        return id;
    }

    public InstancePlacement placement() {
        return placement;
    }

    public String dungeonId() {
        return dungeonId;
    }

    public DungeonDifficulty difficulty() {
        return difficulty;
    }

    public List<UUID> partyMemberIds() {
        return partyMemberIds;
    }

    public int partySize() {
        return partyMemberIds.size();
    }

    /** Quien se va a media corrida deja de contar: si no, el grupo nunca "caía entero". */
    public void removeMember(UUID playerId) {
        partyMemberIds.remove(playerId);
        markRevived(playerId);
        awaySince.remove(playerId);
    }

    /** Quien puede reiniciarla; si se fue del grupo, el primero que queda. */
    public UUID leaderId() {
        if (leaderId != null && partyMemberIds.contains(leaderId)) {
            return leaderId;
        }
        return partyMemberIds.isEmpty() ? null : partyMemberIds.get(0);
    }

    public void setLeader(UUID leaderId) {
        this.leaderId = leaderId;
    }

    public boolean paused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /** Se desconectó: conserva su sitio, pero no cuenta para la derrota hasta que vuelva. */
    public void markAway(UUID playerId, long now) {
        if (partyMemberIds.contains(playerId)) {
            awaySince.putIfAbsent(playerId, now);
        }
    }

    public boolean isAway(UUID playerId) {
        return awaySince.containsKey(playerId);
    }

    public void markBack(UUID playerId) {
        awaySince.remove(playerId);
    }

    /** Desde cuándo está ausente; 0 si no lo está. */
    public long awaySince(UUID playerId) {
        return awaySince.getOrDefault(playerId, 0L);
    }

    /** Los miembros que están jugando: el grupo sin los ausentes. */
    public List<UUID> presentMembers() {
        return partyMemberIds.stream().filter(id -> !awaySince.containsKey(id)).toList();
    }

    /** Queda alguien en el grupo y no hay nadie conectado. */
    public boolean allAway() {
        return !partyMemberIds.isEmpty() && presentMembers().isEmpty();
    }

    public void rememberReturnLocation(Player player) {
        returnLocations.put(player.getUniqueId(), player.getLocation());
    }

    public void rememberReturnLocation(UUID playerId, Location location) {
        returnLocations.put(playerId, location);
    }

    public Location returnLocation(UUID playerId) {
        return returnLocations.get(playerId);
    }

    public long startedAtMillis() {
        return startedAtMillis;
    }

    /** Tiempo jugado; tras retomar incluye lo jugado antes de suspender, no el tiempo suspendida. */
    public long elapsedMillis() {
        return clock.getAsLong() - startedAtMillis;
    }

    /** Al retomar una corrida suspendida: lo que se guardó de ella. */
    public void restore(int retries, int sharedLives, Map<UUID, Double> damage, long elapsedMillis) {
        this.retriesUsed = retries;
        this.sharedLivesRemaining = sharedLives;
        this.damageContribution.putAll(damage);
        this.startedAtMillis = clock.getAsLong() - elapsedMillis;
    }

    public DungeonSessionState state() {
        return state;
    }

    public void setState(DungeonSessionState state) {
        this.state = state;
    }

    public int currentRoomIndex() {
        return currentRoomIndex;
    }

    public void enterRoom(int roomIndex) {
        this.currentRoomIndex = roomIndex;
        this.roomStartsAtMillis = 0;
        this.roomEnteredAtMillis = clock.getAsLong();
        this.activeWaveIndex = -1;
        this.waveMobsRemaining = 0;
        this.pendingWaveIndex = -1;
        this.waveEntityIds.clear();
        this.bossEntityId = null;
        this.objectiveProgress.clear();
        this.currentRoomEntityIds.clear();
    }

    // ============ Respiro tras caer el grupo (retry-delay) ============

    public void delayRoomStart(long untilMillis) {
        this.roomStartsAtMillis = untilMillis;
    }

    /** La sala aún no ha vuelto a empezar: sin criaturas, sin tiempo que cuente y sin poder superarse. */
    public boolean waitingToStart() {
        return roomStartsAtMillis > 0;
    }

    public long roomStartsAtMillis() {
        return roomStartsAtMillis;
    }

    /** La sala empieza ahora: sus tiempos cuentan desde aquí. */
    public void markRoomStarted() {
        this.roomStartsAtMillis = 0;
        this.roomEnteredAtMillis = clock.getAsLong();
    }

    // ============ Oleada en espera (delay-before) ============

    public void scheduleWave(int waveIndex, long atMillis) {
        this.pendingWaveIndex = waveIndex;
        this.pendingWaveAtMillis = atMillis;
    }

    /** @return la oleada que espera su {@code delay-before}, o -1 */
    public int pendingWaveIndex() {
        return pendingWaveIndex;
    }

    public long pendingWaveAtMillis() {
        return pendingWaveAtMillis;
    }

    public void clearPendingWave() {
        this.pendingWaveIndex = -1;
    }

    // ============ Quién es quién entre las criaturas ============

    public void trackBoss(UUID entityId) {
        trackSpawnedEntity(entityId);
        bossEntityId = entityId;
    }

    public boolean isBoss(UUID entityId) {
        return entityId.equals(bossEntityId);
    }

    public void trackWaveEntity(UUID entityId) {
        trackSpawnedEntity(entityId);
        waveEntityIds.add(entityId);
    }

    /** @return true si era de la oleada en curso (y ya no cuenta) */
    public boolean removeWaveEntity(UUID entityId) {
        return waveEntityIds.remove(entityId);
    }

    /** Criatura de adorno o refuerzo: se limpia con la corrida, pero no hace falta matarla para seguir. */
    public void trackExtraEntity(UUID entityId) {
        spawnedEntityIds.add(entityId);
    }

    public long roomEnteredAtMillis() {
        return roomEnteredAtMillis;
    }

    public int checkpointRoomIndex() {
        return checkpointRoomIndex;
    }

    public void setCheckpointRoomIndex(int checkpointRoomIndex) {
        this.checkpointRoomIndex = checkpointRoomIndex;
    }

    public int retriesUsed() {
        return retriesUsed;
    }

    public void incrementRetries() {
        retriesUsed++;
    }

    public int activeWaveIndex() {
        return activeWaveIndex;
    }

    public void startWave(int waveIndex, int mobCount) {
        this.activeWaveIndex = waveIndex;
        this.waveStartedAtMillis = clock.getAsLong();
        this.waveMobsRemaining = mobCount;
    }

    public long waveStartedAtMillis() {
        return waveStartedAtMillis;
    }

    public int waveMobsRemaining() {
        return waveMobsRemaining;
    }

    public void decrementWaveMobsRemaining() {
        waveMobsRemaining = Math.max(0, waveMobsRemaining - 1);
    }

    public Set<UUID> spawnedEntityIds() {
        return spawnedEntityIds;
    }

    public Set<UUID> currentRoomEntityIds() {
        return currentRoomEntityIds;
    }

    public void trackSpawnedEntity(UUID entityId) {
        spawnedEntityIds.add(entityId);
        currentRoomEntityIds.add(entityId);
    }

    /** La vida que no cupo en el tope del servidor, como divisor del daño que recibe. */
    void toughness(UUID entityId, double toughness) {
        if (toughness > 1.001) {
            this.toughness.put(entityId, toughness);
        }
    }

    double toughness(UUID entityId) {
        return toughness.getOrDefault(entityId, 1.0);
    }

    public void untrackEntity(UUID entityId) {
        toughness.remove(entityId);
        spawnedEntityIds.remove(entityId);
        currentRoomEntityIds.remove(entityId);
    }

    public int getObjectiveProgress(int objectiveIndex) {
        return objectiveProgress.getOrDefault(objectiveIndex, 0);
    }

    public void addObjectiveProgress(int objectiveIndex, int amount) {
        objectiveProgress.merge(objectiveIndex, amount, Integer::sum);
    }

    public void addDamageContribution(UUID playerId, double amount) {
        damageContribution.merge(playerId, amount, Double::sum);
    }

    public Map<UUID, Double> damageContribution() {
        return damageContribution;
    }

    public double totalDamage() {
        return damageContribution.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    public Set<UUID> deadPlayers() {
        return deadPlayers;
    }

    /** Está dentro jugando: ni caído ni fuera del grupo. A quien cayó y reapareció en su casa no le alcanzan las reglas. */
    public boolean isAlive(UUID playerId) {
        return partyMemberIds.contains(playerId) && !deadPlayers.contains(playerId);
    }

    public void markDead(UUID playerId) {
        deadPlayers.add(playerId);
        deathTimestamps.put(playerId, clock.getAsLong());
        deathCount++;
    }

    public void markRevived(UUID playerId) {
        deadPlayers.remove(playerId);
        deathTimestamps.remove(playerId);
    }

    public long deathTimestamp(UUID playerId) {
        return deathTimestamps.getOrDefault(playerId, 0L);
    }

    /** Han caído todos los presentes; los ausentes no cuentan, y sin nadie presente no hay derrota. */
    public boolean isFullyWiped() {
        List<UUID> present = presentMembers();
        return !present.isEmpty() && deadPlayers.containsAll(present);
    }

    public int deathCount() {
        return deathCount;
    }

    public void setSharedLivesRemaining(int sharedLivesRemaining) {
        this.sharedLivesRemaining = sharedLivesRemaining;
    }

    public int sharedLivesRemaining() {
        return sharedLivesRemaining;
    }

    public void decrementSharedLives() {
        if (sharedLivesRemaining > 0) {
            sharedLivesRemaining--;
        }
    }

}
