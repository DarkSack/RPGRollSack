package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.body.BodyMark;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/** Un clic en el cuerpo, izquierdo o derecho, abre la tienda; y al cuerpo no le pasa nada más. */
public final class TraderBodyListener implements Listener {

    /** Un clic puede llegar por varios eventos (las dos manos, el modelo y su entidad). */
    private static final long CLICK_MILLIS = 300;

    private final TraderSpawnService spawns;
    private final BiConsumer<Player, TraderVisit> open;
    private final LangManager lang;
    private final Clock clock;
    private final Map<UUID, Long> lastClick = new HashMap<>();

    public TraderBodyListener(TraderSpawnService spawns, BiConsumer<Player, TraderVisit> open, LangManager lang,
                              Clock clock) {
        this.spawns = spawns;
        this.open = open;
        this.lang = lang;
        this.clock = clock;
    }

    /** También el clic en un modelo de FreeMinecraftModels: su evento es hijo de este. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (protect(event.getRightClicked(), event) && event.getHand() == EquipmentSlot.HAND) {
            click(event.getPlayer(), event.getRightClicked());
        }
    }

    /** El cuerpo es invulnerable, así que un golpe normal no llega a ser un evento de daño. */
    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (protect(event.getAttacked(), event)) {
            click(event.getPlayer(), event.getAttacked());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageEvent event) {
        if (protect(event.getEntity(), event) && event instanceof EntityDamageByEntityEvent by
                && by.getDamager() instanceof Player player) {
            click(player, event.getEntity());
        }
    }

    @EventHandler
    public void onTransform(EntityTransformEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler
    public void onPortal(EntityPortalEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler
    public void onLeash(PlayerLeashEntityEvent event) {
        protect(event.getEntity(), event);
    }

    /** Ni subirse a un comerciante ni meterlo en una barca. */
    @EventHandler
    public void onMount(EntityMountEvent event) {
        if (!protect(event.getEntity(), event)) {
            protect(event.getMount(), event);
        }
    }

    @EventHandler
    public void onCareer(VillagerCareerChangeEvent event) {
        protect(event.getEntity(), event);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (BodyMark.of(event.getEntity()).isPresent()) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    /**
     * WorldGuard y parecidos cancelan toda criatura creada por un plugin. Un permanente lo puso un admin a propósito y
     * aparece igual; uno de paso respeta la región.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawn(EntitySpawnEvent event) {
        if (event.isCancelled() && BodyMark.of(event.getEntity()).filter(spawns::permanent).isPresent()) {
            event.setCancelled(false);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }

    private static boolean protect(Entity entity, Cancellable event) {
        if (BodyMark.of(entity).isEmpty()) {
            return false;
        }
        event.setCancelled(true);
        return true;
    }

    private void click(Player player, Entity body) {
        long now = clock.millis();
        Long last = lastClick.get(player.getUniqueId());
        if (last != null && now - last < CLICK_MILLIS) {
            return;
        }
        lastClick.put(player.getUniqueId(), now);
        UUID instance = BodyMark.of(body).orElseThrow();
        spawns.traderOf(instance).ifPresent(trader -> {
            List<String> greet = trader.dialogue().getOrDefault("greet", List.of());
            if (!greet.isEmpty()) {
                lang.send(player, "trader.says", "trader", trader.displayName(), "line",
                        greet.get(ThreadLocalRandom.current().nextInt(greet.size()))
                                .replace("{player}", player.getName()));
            }
            open.accept(player, new TraderVisit(trader, instance));
        });
    }
}
