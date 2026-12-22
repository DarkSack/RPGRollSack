package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.body.Bodies;
import com.sack.rpgroll.traders.integration.Moments;
import com.sack.rpgroll.traders.model.SpawnConditions.Weather;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

/** {@link SpawnWorld} sobre el servidor de verdad. */
public final class BukkitSpawnWorld implements SpawnWorld {

    private final Bodies bodies;
    private final LangManager lang;
    private final ReputationService reputation;
    private final BiPredicate<Location, Integer> camp;
    private final Moments moments;
    private final Builds builds;
    /** Por referencia y no por {@code Bukkit.getEntity}, que no encuentra las de chunks a medio descargar. */
    private final Map<UUID, LivingEntity> entities = new HashMap<>();

    /** @param camp ¿hay un campamento encendido a esos bloques de ahí? */
    public BukkitSpawnWorld(Bodies bodies, LangManager lang, ReputationService reputation, BiPredicate<Location, Integer> camp,
                            Moments moments, Builds builds) {
        this.bodies = bodies;
        this.lang = lang;
        this.reputation = reputation;
        this.camp = camp;
        this.moments = moments;
        this.builds = builds;
    }

    @Override
    public boolean chunkLoaded(TraderInstance i) {
        World w = Bukkit.getWorld(i.world());
        return w != null && w.isChunkLoaded(i.chunkX(), i.chunkZ());
    }

    @Override
    public boolean alive(UUID entity) {
        LivingEntity e = entities.get(entity);
        return e != null && e.isValid();
    }

    @Override
    public Optional<UUID> create(TraderDef trader, TraderInstance i) {
        World w = Bukkit.getWorld(i.world());
        if (w == null) {
            return Optional.empty();
        }
        return bodies.spawn(trader, i.id(), new Location(w, i.x(), i.y(), i.z(), i.yaw(), 0)).map(e -> {
            entities.put(e.getUniqueId(), e);
            return e.getUniqueId();
        });
    }

    @Override
    public void remove(UUID entity) {
        LivingEntity e = entities.remove(entity);
        if (e != null) {
            bodies.remove(e);
        }
    }

    @Override
    public void refresh(UUID entity) {
        LivingEntity e = entities.get(entity);
        if (e != null) {
            bodies.refresh(e);
        }
    }

    @Override
    public List<Near> players(int radius) {
        List<Near> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() != GameMode.SPECTATOR && !p.isDead()) {
                Location at = p.getLocation();
                out.add(new Near(p.getUniqueId(), p.getWorld().getName(), at.getBlockX(), at.getBlockY(),
                        at.getBlockZ(), () -> context(p, radius), new WorldTerrain(p.getWorld(), builds),
                        blocks -> camp.test(at, blocks)));
            }
        }
        return out;
    }

    @Override
    public SpawnContext context(Player p, int radius) {
        World w = p.getWorld();
        Location at = p.getLocation();
        Weather weather = w.isThundering() && w.hasStorm() ? Weather.THUNDER
                : w.hasStorm() ? Weather.RAIN : Weather.CLEAR;
        return new SpawnContext(w.getName(), w.getEnvironment().name(), at.getBlock().getBiome().getKey().toString(),
                new WorldTerrain(w, builds).structuresNear(at.getBlockX(), at.getBlockZ(), radius),
                (int) Math.floorMod(w.getTime(), 24000L), LocalDate.now().getDayOfWeek(), weather,
                Bukkit.getOnlinePlayers().size(), p::hasPermission,
                (faction, level) -> reputation.atLeast(p.getUniqueId(), Target.faction(faction), level),
                moments.season(at).orElse(null));
    }

    @Override
    public void announce(TraderDef trader, TraderInstance i, boolean appears, SpawnSettings settings) {
        World w = Bukkit.getWorld(i.world());
        if (w == null || !chunkLoaded(i)) {
            return;
        }
        Location at = new Location(w, i.x(), i.y(), i.z());
        SpawnSettings.Effect effect = appears ? settings.appear() : settings.leave();
        if (!effect.sound().isBlank()) {
            w.playSound(at, effect.sound(), SoundCategory.NEUTRAL, 1f, 1f);
        }
        NamespacedKey key = effect.particle().isBlank() ? null : NamespacedKey.fromString(effect.particle());
        Particle particle = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        if (particle != null && particle.getDataType() == Void.class) { // las que piden datos (color, bloque) no
            w.spawnParticle(particle, at.clone().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.02);
        }
        int radius = settings.announceRadius();
        for (Player p : w.getPlayers()) {
            if (radius > 0 && p.getLocation().distanceSquared(at) <= (double) radius * radius) {
                lang.send(p, appears ? "trader.appeared" : "trader.left", "trader", trader.displayName());
            }
        }
    }
}
