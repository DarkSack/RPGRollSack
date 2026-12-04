package com.sack.rpgroll.combat.api;

import com.sack.rpgroll.combat.model.AttackKind;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Un ataque va a alcanzar a un objetivo. Cancelarlo se lo salta; los demás objetivos siguen. Después llega el
 * {@code EntityDamageByEntityEvent} de siempre, ya con el daño del ataque.
 */
public final class CombatHitEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final LivingEntity target;
    private final String family;
    private final AttackKind kind;
    private final String attack;
    private final boolean main;
    private final boolean backstab;
    private boolean cancelled;

    public CombatHitEvent(Player player, LivingEntity target, String family, AttackKind kind, String attack,
                          boolean main, boolean backstab) {
        super(player);
        this.target = target;
        this.family = family;
        this.kind = kind;
        this.attack = attack;
        this.main = main;
        this.backstab = backstab;
    }

    public LivingEntity getTarget() {
        return target;
    }

    public String getFamily() {
        return family;
    }

    public AttackKind getKind() {
        return kind;
    }

    public String getAttack() {
        return attack;
    }

    /** Si es el objetivo principal y no uno de los del área. */
    public boolean isMain() {
        return main;
    }

    /** Si el atacante está a su espalda. */
    public boolean isBackstab() {
        return backstab;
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
