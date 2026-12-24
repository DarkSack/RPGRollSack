package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.core.MobSkill;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Estado en memoria de un mob activo en el mundo: contribución de daño
 * por jugador (para loot PER_PLAYER), cooldowns de skill, fase actual,
 * progreso de patrulla y jugadores previamente detectados en rango.
 * No persiste — si el mob sobrevive un reinicio del server, este estado
 * se reconstruye vacío (aceptable: solo afecta loot-tracking/cooldowns
 * en curso, no la identidad del mob, que sí persiste vía PDC).
 */
public class ActiveMobState {

    private final UUID entityId;
    private final String definitionId;

    private int patrolIndex = 0;
    private int phaseIndex = -1;
    private long lastPeriodicMillis = 0;
    private long lastMeleeMillis = 0;
    private Map<String, Double> statMultipliers = Map.of();
    private boolean attacking;
    private boolean fighting;
    private String followUp;
    private org.bukkit.Location stillAt;
    private long stillFrom;
    private Set<UUID> winners;
    private long nextAttackMillis;
    private long invulnerableUntil;
    private List<String> lastAttacks = List.of();
    private final Map<String, Long> attackReady = new HashMap<>();
    private final Map<String, Double> learned = new HashMap<>();
    private final com.sack.rpgroll.mobs.attack.Tracker tracker = new com.sack.rpgroll.mobs.attack.Tracker();
    private long farFrom = -1;
    private long nextPunishMillis;
    private com.sack.rpgroll.mobs.flight.Flight flight;
    private List<com.sack.rpgroll.mobs.parts.PartDefinition> parts = List.of();
    private final Set<String> shed = new HashSet<>();
    private boolean buried;
    private double damageFactor = 1;

    private final Map<UUID, Double> damageContribution = new HashMap<>();
    private final Map<String, Long> skillCooldowns = new HashMap<>();
    private final Set<UUID> playersInRange = new HashSet<>();
    private final List<MobSkill> activeSkills = new ArrayList<>();

    public ActiveMobState(UUID entityId, String definitionId, List<MobSkill> baseSkills) {
        this.entityId = entityId;
        this.definitionId = definitionId;
        this.activeSkills.addAll(baseSkills);
    }

    public UUID entityId() {
        return entityId;
    }

    public String definitionId() {
        return definitionId;
    }

    public int patrolIndex() {
        return patrolIndex;
    }

    public void advancePatrol(int max) {
        patrolIndex = max <= 0 ? 0 : (patrolIndex + 1) % max;
    }

    public int phaseIndex() {
        return phaseIndex;
    }

    public void setPhaseIndex(int phaseIndex) {
        this.phaseIndex = phaseIndex;
    }

    public boolean isPeriodicDue(long intervalMillis) {
        return System.currentTimeMillis() - lastPeriodicMillis >= intervalMillis;
    }

    public void markPeriodicFired() {
        lastPeriodicMillis = System.currentTimeMillis();
    }

    public void addDamageContribution(UUID player, double amount) {
        damageContribution.merge(player, amount, Double::sum);
    }

    public Map<UUID, Double> damageContribution() {
        return damageContribution;
    }

    public boolean isSkillOnCooldown(String skillId, long cooldownMillis) {
        Long last = skillCooldowns.get(skillId);
        return last != null && System.currentTimeMillis() - last < cooldownMillis;
    }

    public void markSkillUsed(String skillId) {
        skillCooldowns.put(skillId, System.currentTimeMillis());
    }

    public Set<UUID> playersInRange() {
        return playersInRange;
    }

    public List<MobSkill> activeSkills() {
        return activeSkills;
    }

    public void addSkills(List<MobSkill> skills) {
        activeSkills.addAll(skills);
    }

    /** Lo que la dificultad multiplica su daño, en todas las fases. */
    public void damageFactor(double factor) {
        damageFactor = factor;
    }

    /** Multiplicador de la fase actual para {@code key} (p. ej. {@code damage}); 1.0 si no hay. */
    public double statMultiplier(String key) {
        Double value = statMultipliers.get(key);
        return (value == null ? 1.0 : value) * (key.equals("damage") ? damageFactor : 1);
    }

    public void setStatMultipliers(Map<String, Double> statMultipliers) {
        this.statMultipliers = statMultipliers == null ? Map.of() : Map.copyOf(statMultipliers);
    }

    /** Los que cobran; {@code null} = el reparto de siempre (quien lo mató y quien le hizo daño). */
    public Set<UUID> winners() {
        return winners;
    }

    public void winners(Set<UUID> winners) {
        this.winners = Set.copyOf(winners);
    }

    /** Tenía a quién atacar en la última pasada: al dejar de tenerlo, salta {@code LOSE_TARGET}. */
    public boolean fighting() {
        return fighting;
    }

    public void fighting(boolean fighting) {
        this.fighting = fighting;
    }

    /** Está avisando un ataque. */
    public boolean attacking() {
        return attacking;
    }

    public void attacking(boolean attacking) {
        this.attacking = attacking;
    }

    /** Empieza ese ataque, que no vuelve a salir hasta {@code readyMillis}. */
    public void attackStarted(String id, long readyMillis) {
        attacking = true;
        attackReady.put(id, readyMillis);
        lastAttacks = lastAttacks.isEmpty() ? List.of(id) : List.of(lastAttacks.getLast(), id);
    }

    public long attackReadyMillis(String id) {
        return attackReady.getOrDefault(id, 0L);
    }

    /** El ataque que encadena con el que acaba de dar, o {@code null}. */
    public String followUp() {
        return followUp;
    }

    public void followUp(String id) {
        followUp = id;
    }

    /** Milisegundos que lleva su objetivo sin apartarse de donde está. */
    public long stillSince(org.bukkit.Location at, long now) {
        if (stillAt == null || !java.util.Objects.equals(stillAt.getWorld(), at.getWorld())
                || stillAt.distanceSquared(at) > 1.5 * 1.5) {
            stillAt = at.clone();
            stillFrom = now;
        }
        return now - stillFrom;
    }

    /** Milisegundos que lleva su objetivo lejos; 0 si no lo está. */
    public long farSince(boolean far, long now) {
        if (!far) {
            farFrom = -1;
            return 0;
        }
        if (farFrom < 0) {
            farFrom = now;
        }
        return now - farFrom;
    }

    /** Cómo se mueven los que pelean con ella. */
    public com.sack.rpgroll.mobs.attack.Tracker tracker() {
        return tracker;
    }

    /** Por cuánto se multiplica el peso de ese ataque según cómo le ha ido con él: 1 si aún no se sabe. */
    public double learned(String attack) {
        return learned.getOrDefault(attack, 1.0);
    }

    /** Ha acertado a alguien, o lo han esquivado todos. */
    public void learn(String attack, boolean landed) {
        learned.put(attack, Math.clamp(learned(attack) * (landed ? 1.15 : 0.7), 0.35, 1.5));
    }

    /** Desde cuándo puede volver a cortar su descanso para castigar a quien se cura. */
    public long nextPunishMillis() {
        return nextPunishMillis;
    }

    public void punishAgainAt(long millis) {
        nextPunishMillis = millis;
    }

    /** Los dos últimos, el más reciente al final. */
    public List<String> lastAttacks() {
        return lastAttacks;
    }

    public long nextAttackMillis() {
        return nextAttackMillis;
    }

    public void restUntil(long millis) {
        nextAttackMillis = millis;
    }

    /** Al entrar en una fase con {@code invulnerable}, nada le hace daño durante ese tiempo. */
    public void enterPhase(MobPhase phase) {
        invulnerableUntil = System.currentTimeMillis() + phase.invulnerableMillis();
        learned.clear();
    }

    public boolean invulnerable() {
        return buried || System.currentTimeMillis() < invulnerableUntil;
    }

    /** Cómo va su vuelo, o {@code null} si no vuela. */
    public com.sack.rpgroll.mobs.flight.Flight flight() {
        return flight;
    }

    public void flight(com.sack.rpgroll.mobs.flight.Flight flight) {
        this.flight = flight;
    }

    /** De qué partes está hecha. */
    public List<com.sack.rpgroll.mobs.parts.PartDefinition> parts() {
        return parts;
    }

    public void parts(List<com.sack.rpgroll.mobs.parts.PartDefinition> parts) {
        this.parts = List.copyOf(parts);
    }

    /** Está bajo tierra: ni anda, ni ataca, ni recibe daño. */
    public boolean buried() {
        return buried;
    }

    public void buried(boolean buried) {
        this.buried = buried;
    }

    /** Ids de las partes que ha perdido para siempre en esta pelea. */
    public Set<String> shed() {
        return shed;
    }

    /** Sube, vuela, baja o está aturdida: ni anda, ni muerde, ni la mueve nadie más. */
    public boolean airborne() {
        return flight != null && flight.stage() != com.sack.rpgroll.mobs.flight.Flight.Stage.GROUND;
    }

    public long lastMeleeMillis() {
        return lastMeleeMillis;
    }

    public void markMelee(long nowMillis) {
        lastMeleeMillis = nowMillis;
    }

}
