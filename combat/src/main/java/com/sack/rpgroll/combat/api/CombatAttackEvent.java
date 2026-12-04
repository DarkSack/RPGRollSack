package com.sack.rpgroll.combat.api;

import com.sack.rpgroll.combat.model.AttackKind;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Un jugador empieza un ataque. Cancelarlo lo evita: no gasta stamina ni avanza el combo. */
public final class CombatAttackEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String weapon;
    private final String family;
    private final AttackKind kind;
    private final String attack;
    private boolean cancelled;

    public CombatAttackEvent(Player player, String weapon, String family, AttackKind kind, String attack) {
        super(player);
        this.weapon = weapon;
        this.family = family;
        this.kind = kind;
        this.attack = attack;
    }

    /** Id del archivo de {@code weapons/}. */
    public String getWeapon() {
        return weapon;
    }

    /** Id del archivo de {@code combos/}. */
    public String getFamily() {
        return family;
    }

    public AttackKind getKind() {
        return kind;
    }

    /** Id del ataque dentro de la familia. */
    public String getAttack() {
        return attack;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
