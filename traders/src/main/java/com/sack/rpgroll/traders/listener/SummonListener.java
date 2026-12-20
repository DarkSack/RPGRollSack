package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.model.SpawnType;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

/** Clic derecho en el suelo con el ítem de un comerciante SUMMONED: lo llama y gasta uno. */
public final class SummonListener implements Listener {

    private record Use(UUID player, String trader) {
    }

    private final TraderSpawnService spawns;
    private final TraderRegistry registry;
    private final ItemMatcher matcher;
    private final BiPredicate<Player, TraderDef> refuses;
    private final LangManager lang;
    private final Clock clock;
    /** Hasta cuándo no puede volver a llamarlo. */
    private final Map<Use, Long> cooldowns = new HashMap<>();

    /** @param refuses ¿se niega a comerciar con él? Se lo dice y no viene */
    public SummonListener(TraderSpawnService spawns, TraderRegistry registry, ItemMatcher matcher,
                          BiPredicate<Player, TraderDef> refuses, LangManager lang, Clock clock) {
        this.spawns = spawns;
        this.registry = registry;
        this.matcher = matcher;
        this.refuses = refuses;
        this.lang = lang;
        this.clock = clock;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || item == null || block == null) {
            return;
        }
        TraderDef trader = summonedBy(item).orElse(null);
        // Abrir un cofre con el ítem en la mano es abrir el cofre.
        if (trader == null || block.getState(false) instanceof InventoryHolder) {
            return;
        }
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (refuses.test(player, trader)) {
            return;
        }
        long now = clock.millis();
        cooldowns.values().removeIf(until -> until <= now);
        Use use = new Use(player.getUniqueId(), trader.id());
        Long until = cooldowns.get(use);
        if (until != null) {
            lang.send(player, "trader.summon_cooldown", "trader", trader.displayName(), "minutes",
                    (until - now + 59_999) / 60_000);
            return;
        }
        Block feet = block.isPassable() ? block : block.getRelative(BlockFace.UP);
        if (!feet.isPassable() || !feet.getRelative(BlockFace.UP).isPassable()
                || !trader.spawn().conditions().heightAllowed(feet.getY())
                || feet.getLightLevel() > trader.spawn().conditions().maxLight()
                || !spawns.allowedFor(player, trader)) {
            lang.send(player, "trader.summon_not_here", "trader", trader.displayName());
            return;
        }
        Location at = new Location(feet.getWorld(), feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                player.getLocation().getYaw() + 180, 0);
        if (spawns.summon(trader, at).isEmpty()) {
            lang.send(player, "trader.summon_not_here", "trader", trader.displayName());
            return;
        }
        cooldowns.put(use, now + trader.spawn().summon().cooldown().toMillis());
        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
            player.getInventory().setItem(event.getHand(), item);
        }
    }

    private Optional<TraderDef> summonedBy(ItemStack item) {
        return registry.traders().stream().filter(t -> t.spawn() != null && t.spawn().type() == SpawnType.SUMMONED
                && matcher.matches(item, t.spawn().summon().item())).findFirst();
    }
}
