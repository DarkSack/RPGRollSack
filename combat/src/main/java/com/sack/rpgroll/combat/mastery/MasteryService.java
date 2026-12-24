package com.sack.rpgroll.combat.mastery;

import com.sack.rpgroll.combat.api.CombatMasteryEvent;
import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.event.ClickEvent;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * Maestrías de los jugadores conectados: experiencia por combate, niveles, árbol y bonos. Se cargan al entrar y se
 * guardan al salir, cada pocos minutos y al apagar.
 */
public final class MasteryService {

    /** El coste más bajo al que pueden dejar algo los bonos: nunca gratis. */
    private static final double MIN_COST = 0.2;

    private final Plugin plugin;
    private final LangManager lang;
    private final MasteryStore store;
    private final Function<String, String> familyName;
    private final Map<UUID, Map<String, MasteryProfile>> online = new HashMap<>();
    private final Map<UUID, XpLimiter> limiters = new HashMap<>();
    private final Set<UUID> dirty = new HashSet<>();
    /** Los que no se pudieron leer: no se guardan, para no perder lo que haya en su archivo. */
    private final Set<UUID> unreadable = new HashSet<>();
    /** Lo último de cada uno que aún no está en el disco. */
    private final Map<UUID, String> writing = new ConcurrentHashMap<>();
    private MasterySettings settings = MasterySettings.DISABLED;

    /** Lo que sale de un intento de reinicio. */
    public enum Reset {
        OK, DISABLED, COOLDOWN, NOTHING
    }

    public MasteryService(Plugin plugin, LangManager lang, MasteryStore store, Function<String, String> familyName) {
        this.plugin = plugin;
        this.lang = lang;
        this.store = store;
        this.familyName = familyName;
    }

    public void configure(MasterySettings settings) {
        this.settings = settings;
        limiters.clear();
    }

    public MasterySettings settings() {
        return settings;
    }

    // ============ Carga y guardado ============

    public void load(Player player) {
        UUID id = player.getUniqueId();
        String pending = writing.get(id);
        try {
            // Volvió antes de que se escribiera lo de su última visita: el archivo todavía es el viejo.
            online.put(id, pending == null ? store.load(id) : MasteryStore.parse(pending));
            unreadable.remove(id);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().log(Level.WARNING, "No se pudo leer la maestría de " + player.getName() + ": juega desde "
                    + "cero y no se guarda nada hasta arreglar su archivo (mastery/" + id + ".yml)", e);
            online.put(id, new LinkedHashMap<>());
            unreadable.add(id);
        }
    }

    public void unload(Player player) {
        save(player.getUniqueId(), true);
        online.remove(player.getUniqueId());
        limiters.remove(player.getUniqueId());
    }

    /** Guarda los que cambiaron; {@code async} para el guardado periódico. */
    public void saveDirty(boolean async) {
        for (UUID id : Set.copyOf(dirty)) {
            save(id, async);
        }
        if (!async) {
            writing.keySet().forEach(this::write);
        }
    }

    private void save(UUID id, boolean async) {
        Map<String, MasteryProfile> data = online.get(id);
        if (data == null || !dirty.remove(id) || unreadable.contains(id)) {
            return;
        }
        writing.put(id, MasteryStore.serialize(data));
        if (async) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(id));
        } else {
            write(id);
        }
    }

    /** De uno en uno y siempre lo último: dos guardados seguidos no pueden acabar al revés. Si falla, sigue pendiente. */
    private synchronized void write(UUID id) {
        String text = writing.get(id);
        if (text == null) {
            return;
        }
        try {
            store.write(id, text);
            writing.remove(id, text);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "No se pudo guardar la maestría de " + id, e);
        }
    }

    private MasteryProfile profile(Player player, String family) {
        return online.computeIfAbsent(player.getUniqueId(), id -> new LinkedHashMap<>())
                .computeIfAbsent(family, f -> new MasteryProfile());
    }

    /** Las familias con algo, para enseñarlas. */
    public Map<String, MasteryProfile> profiles(Player player) {
        return Map.copyOf(online.getOrDefault(player.getUniqueId(), Map.of()));
    }

    // ============ Nivel y bonos ============

    /** Nivel en la familia. Con las maestrías apagadas todo está desbloqueado. */
    public int level(Player player, String family) {
        return settings.enabled() ? settings.curve().level(profile(player, family).xp()) : Integer.MAX_VALUE;
    }

    public double xp(Player player, String family) {
        return profile(player, family).xp();
    }

    /** Puntos del árbol sin gastar. */
    public int freePoints(Player player, String family) {
        MasteryProfile p = profile(player, family);
        return settings.points(settings.curve().level(p.xp())) - settings.tree().spent(p.ranks());
    }

    public double bonus(Player player, String family, Bonus bonus) {
        if (!settings.enabled()) {
            return 0;
        }
        MasteryProfile p = profile(player, family);
        int above = settings.curve().level(p.xp()) - 1;
        double perLevel = switch (bonus) {
            case DAMAGE -> settings.damagePerLevel() * above;
            case STAMINA -> settings.staminaPerLevel() * above;
            default -> 0;
        };
        return perLevel + settings.tree().bonus(p.ranks(), bonus);
    }

    /** Multiplicador del daño de los ataques. */
    public double damage(Player player, String family) {
        return 1 + bonus(player, family, Bonus.DAMAGE);
    }

    /** Multiplicador de un coste (stamina, guardia, esquiva o recarga de técnica). */
    public double cost(Player player, String family, Bonus bonus) {
        return Math.max(MIN_COST, 1 - bonus(player, family, bonus));
    }

    /** La guardia de la familia con los bonos del jugador. */
    public Guard guard(Player player, String family, Guard guard) {
        int parry = guard.parryWindow() > 0 ? (int) Math.round(bonus(player, family, Bonus.PARRY)) : 0;
        return new Guard(guard.reduction(), guard.angle(), guard.stamina() * cost(player, family, Bonus.GUARD),
                guard.parryWindow() + parry, guard.raiseTicks(), guard.axeDisable());
    }

    // ============ Experiencia ============

    /**
     * Un golpe de Combat que hizo daño.
     *
     * @param before vida del objetivo justo antes del golpe
     * @param dealt  daño final
     */
    public void award(Player player, String family, LivingEntity target, double before, double dealt) {
        var health = target.getAttribute(Attribute.MAX_HEALTH);
        award(player, family, target.getUniqueId(), multiplier(player, target),
                health == null ? before : health.getValue(), before, dealt);
    }

    /** La cuenta, sin la entidad: {@code max} es su vida máxima y {@code before} la que le quedaba. */
    void award(Player player, String family, UUID target, double multiplier, double max, double before,
               double dealt) {

        if (!settings.enabled() || dealt <= 0 || before <= 0 || multiplier <= 0) {
            return;
        }
        MasterySettings.Experience rules = settings.experience();
        double amount = Math.min(dealt, before) * rules.perDamage();
        if (dealt >= before) {
            amount += max * rules.kill();
        }
        amount = limiters.computeIfAbsent(player.getUniqueId(), id -> new XpLimiter(rules.perMinute()))
                .grant(target, amount * multiplier, max * rules.perTarget(), System.currentTimeMillis());
        if (amount > 0) {
            gain(player, family, amount);
        }
    }

    double multiplier(Player player, LivingEntity target) {
        MasterySettings.Experience rules = settings.experience();
        if (target == player || target instanceof ArmorStand
                || target instanceof Tameable pet && pet.isTamed()) {
            return 0;
        }
        if (target instanceof Player) {
            return rules.players();
        }
        if (target instanceof Mob mob && !mob.hasAI() && !rules.noAi()) {
            return 0;
        }
        return target.fromMobSpawner() ? rules.spawner() : 1;
    }

    /** Suma experiencia (pasa por {@link CombatMasteryEvent}) y avisa si sube de nivel. */
    public void gain(Player player, String family, double amount) {

        MasteryProfile p = profile(player, family);
        int before = settings.curve().level(p.xp());
        CombatMasteryEvent event = new CombatMasteryEvent(player, family, before, amount);
        if (!event.callEvent() || event.amount() <= 0) {
            return;
        }
        p.xp(p.xp() + event.amount());
        dirty.add(player.getUniqueId());
        int after = settings.curve().level(p.xp());
        if (after > before) {
            player.sendMessage(lang.component("mastery.level_up", "family", familyName.apply(family), "level", after,
                    "points", freePoints(player, family))
                    .clickEvent(ClickEvent.runCommand("/rpgcombat mastery " + family)));
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.7f, 1.3f);
        }
    }

    /** Pone la experiencia justa para {@code level}; los rangos que ya no se pagan se quitan. */
    public void setLevel(Player player, String family, int level) {
        MasteryProfile p = profile(player, family);
        // En céntimos y hacia arriba, como se guarda: redondeada hacia abajo, al volver a entrar tendría un nivel menos.
        p.xp(Math.ceil(settings.curve().total(Math.clamp(level, 1, settings.curve().maxLevel())) * 100) / 100);
        if (freePoints(player, family) < 0) {
            p.clearRanks();
        }
        dirty.add(player.getUniqueId());
    }

    // ============ Árbol ============

    public MasteryTree.Check learn(Player player, String family, String node) {
        MasteryProfile p = profile(player, family);
        MasteryTree.Check check = settings.tree().check(p.ranks(), node, freePoints(player, family));
        if (check == MasteryTree.Check.OK) {
            p.rank(node, p.ranks().getOrDefault(node, 0) + 1);
            dirty.add(player.getUniqueId());
        }
        return check;
    }

    /** @param force sin mirar si está permitido ni la espera (administración) */
    public Reset reset(Player player, String family, boolean force) {
        MasteryProfile p = profile(player, family);
        long now = System.currentTimeMillis();
        if (!force && !settings.resetEnabled()) {
            return Reset.DISABLED;
        }
        if (p.ranks().isEmpty()) {
            return Reset.NOTHING;
        }
        if (!force && p.resetAt() > 0 && now - p.resetAt() < settings.resetCooldownMs()) {
            return Reset.COOLDOWN;
        }
        p.clearRanks();
        p.resetAt(now);
        dirty.add(player.getUniqueId());
        return Reset.OK;
    }

    /** Milisegundos hasta poder reiniciar otra vez. */
    public long resetWait(Player player, String family) {
        MasteryProfile p = profile(player, family);
        return p.resetAt() == 0 ? 0 : Math.max(0, p.resetAt() + settings.resetCooldownMs() - System.currentTimeMillis());
    }
}
