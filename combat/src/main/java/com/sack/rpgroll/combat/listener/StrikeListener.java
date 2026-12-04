package com.sack.rpgroll.combat.listener;

import com.sack.rpgroll.combat.engine.Strike;

import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerItemDamageEvent;

import java.util.function.ObjDoubleConsumer;
import java.util.function.Supplier;

/** Le cambia el daño y el empujón al ataque vanilla mientras es uno de Combat. */
public final class StrikeListener implements Listener {

    private final Supplier<Strike> current;
    private final ObjDoubleConsumer<Player> hurt;

    /** @param hurt a quién y con cuánto daño final acaban de golpear */
    public StrikeListener(Supplier<Strike> current, ObjDoubleConsumer<Player> hurt) {
        this.current = current;
        this.hurt = hurt;
    }

    /** En LOWEST: el core calcula la salud RPG en LOW e Items suma su bono después, sobre este daño. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onStrike(EntityDamageByEntityEvent event) {

        Strike strike = current.get();
        if (strike == null || event.getDamager() != strike.attacker()) {
            return;
        }
        if (event.getCause() == DamageCause.ENTITY_SWEEP_ATTACK) {
            // El área la pone el ataque: con el barrido vanilla encima, los de al lado cobrarían dos veces.
            event.setCancelled(true);
        } else if (event.getCause() == DamageCause.ENTITY_ATTACK && event.getEntity() == strike.target()) {
            event.setDamage(strike.damage(event.getDamage(), event.isCritical()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLanded(EntityDamageByEntityEvent event) {

        Strike strike = current.get();
        if (strike != null && strike.isBetween(event.getDamager(), event.getEntity())) {
            strike.land(event.getFinalDamage());
        }
        if (event.getEntity() instanceof Player victim) {
            hurt.accept(victim, event.getFinalDamage());
        }
    }

    /** El arma se gasta con el objetivo principal; con los demás del área no, como en el barrido vanilla. */
    @EventHandler(ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent event) {
        Strike strike = current.get();
        if (strike != null && strike.isExtraTarget() && event.getPlayer() == strike.attacker()
                && event.getItem().equals(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPush(EntityPushedByEntityAttackEvent event) {
        Strike strike = current.get();
        if (strike != null && strike.isBetween(event.getPushedBy(), event.getEntity())) {
            event.setKnockback(strike.push(event.getKnockback()));
        }
    }
}
