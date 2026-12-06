package com.sack.rpgroll.combat.listener;

import com.sack.rpgroll.combat.defense.DefenseService;
import com.sack.rpgroll.combat.weapon.WeaponItems;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Guardia y esquiva. Se registra después de {@link StrikeListener}: en LOWEST, la guardia tiene que ver el golpe de
 * Combat ya escalado.
 */
public final class DefenseListener implements Listener {

    private final DefenseService defense;
    private final WeaponItems items;

    public DefenseListener(DefenseService defense, WeaponItems items) {
        this.defense = defense;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        defense.onDamage(event);
    }

    /** Sin {@code ignoreCancelled}: Paper lanza los clics al aire ya cancelados. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRaise(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            defense.raise(event.getPlayer(), event.getItem());
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        defense.input(event.getPlayer(), event.getInput());
    }

    /** Las armas propias hechas antes de la guardia, o con otra config, se ponen al día al sacarlas. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        sync(event.getPlayer(), event.getNewSlot());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        sync(player, player.getInventory().getHeldItemSlot());
        sync(player, 40);
    }

    private void sync(Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        if (items.sync(item)) {
            player.getInventory().setItem(slot, item);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        defense.forget(event.getPlayer());
    }
}
