package com.sack.rpgroll.combat.defense;

import com.sack.rpgroll.combat.api.CombatDodgeEvent;
import com.sack.rpgroll.combat.api.CombatGuardEvent;
import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.defense.GuardCheck.Outcome;
import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.engine.Facing;
import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.lang.LangManager;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Guardia, parry, ruptura de guardia y esquiva. Las cuentas están en {@link GuardCheck} y {@link Defender}; aquí se
 * leen del juego y se aplican.
 */
@SuppressWarnings("UnstableApiUsage")
public final class DefenseService {

    private final Plugin plugin;
    private final CombatEngine engine;
    private final WeaponResolver weapons;
    private final LangManager lang;
    private final Map<UUID, Defender> defenders = new HashMap<>();

    public DefenseService(Plugin plugin, CombatEngine engine, WeaponResolver weapons, LangManager lang) {
        this.plugin = plugin;
        this.engine = engine;
        this.weapons = weapons;
        this.lang = lang;
    }

    private CombatSettings.Defense rules() {
        return engine.settings().defense();
    }

    private Defender defender(Player player) {
        return defenders.computeIfAbsent(player.getUniqueId(), id -> new Defender());
    }

    public void forget(Player player) {
        defenders.remove(player.getUniqueId());
    }

    /** La guardia del ítem, si es un arma o escudo de Combat de una familia que bloquea. */
    private Optional<Guard> guardOf(ItemStack item) {
        return weapons.find(item).map(Weapon::family).map(Moveset::guard);
    }

    // ============ Guardia ============

    /** Un clic derecho con {@code item}: si es una guardia, la levanta. */
    public void raise(Player player, ItemStack item) {
        if (rules().guardEnabled() && guardOf(item).isPresent()) {
            defender(player).raise(engine.now());
        }
    }

    /** En LOWEST, después del escalado de los golpes de Combat. */
    public void onDamage(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof Player victim) || !defends(event.getCause())
                || !engine.settings().enabledIn(victim.getWorld().getName())) {
            return;
        }
        Defender defender = defenders.get(victim.getUniqueId());
        if (defender != null && rules().dodge().enabled() && defender.invulnerable(engine.now())) {
            event.setCancelled(true);
            if (defender.perfect()) {
                perfectDodge(victim);
            }
            return;
        }
        if (rules().guardEnabled() && victim.isBlocking()) {
            guard(event, victim, defender);
        }
    }

    private static boolean defends(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK
                || cause == EntityDamageEvent.DamageCause.PROJECTILE;
    }

    private void guard(EntityDamageByEntityEvent event, Player victim, Defender defender) {

        ItemStack item = victim.getActiveItem();
        Weapon weapon = weapons.find(item).filter(w -> w.family().guard() != null).orElse(null);
        BlocksAttacks blocks = item.getData(DataComponentTypes.BLOCKS_ATTACKS);
        if (weapon == null || blocks == null) {
            return;
        }
        // Con los bonos de maestría del que bloquea: menos stamina por golpe y más ventana de parry.
        Guard guard = engine.mastery().guard(victim, weapon.family().id(), weapon.family().guard());

        Entity source = event.getDamager();
        boolean shield = !blocks.damageReductions().isEmpty();
        int raiseTicks = Math.round(blocks.blockDelaySeconds() * 20);
        GuardCheck.Hit hit = new GuardCheck.Hit(shield, shield ? vanillaBlocked(event) : 0,
                Facing.angle(victim.getLocation().getDirection(), victim.getLocation().toVector(),
                        source.getLocation().toVector()),
                event.getDamage(), victim.getActiveItemUsedTime() - raiseTicks,
                defender == null || defender.parryAllowed(rules().parryRechargeTicks()),
                source instanceof Projectile, engine.guardDamage(source),
                victim.getGameMode() == GameMode.CREATIVE ? Double.MAX_VALUE : engine.stamina().value(victim));

        GuardCheck.Result result = GuardCheck.resolve(guard, rules(), hit);
        if (result.outcome() == Outcome.NONE
                || !new CombatGuardEvent(victim, source, result.outcome(), result.blocked(), result.cost())
                .callEvent()) {
            return;
        }

        if (engine.debugging(victim)) {
            lang.send(victim, "debug.guard", "outcome", result.outcome(), "damager", source.getName(),
                    "damage", round(event.getDamage()), "blocked", round(result.blocked()),
                    "cost", round(result.cost()));
        }

        if (result.outcome() == Outcome.PARRY) {
            event.setCancelled(true);
            parry(victim, source);
            return;
        }
        if (!shield) {
            event.setDamage(Math.max(0, event.getDamage() - result.blocked()));
            victim.getWorld().playSound(victim.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.8f,
                    1.5f);
            if (rules().guardDurability() > 0 && victim.getActiveItemHand() != null) {
                EquipmentSlot hand = victim.getActiveItemHand();
                // Al acabar el golpe: si se rompe ahora, vanilla seguiría con un ítem que ya no está.
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (victim.isOnline() && guardOf(victim.getInventory().getItem(hand)).isPresent()) {
                        victim.damageItemStack(hand, rules().guardDurability());
                    }
                });
            }
        }
        if (result.cost() > 0) {
            engine.stamina().spend(victim, result.cost());
        }
        if (result.outcome() == Outcome.BREAK) {
            // Al tick siguiente: vanilla todavía tiene que terminar de parar este golpe con el ítem en alto.
            plugin.getServer().getScheduler().runTask(plugin, () -> breakGuard(victim, item));
        }
    }

    /** Lo que paró vanilla con el escudo. Items mira lo mismo para su disparador de escudo. */
    @SuppressWarnings("deprecation")
    private static double vanillaBlocked(EntityDamageEvent event) {
        return event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                ? Math.max(0, -event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING)) : 0;
    }

    private void parry(Player victim, Entity source) {

        Location at = victim.getEyeLocation().add(victim.getLocation().getDirection().multiply(0.8));
        victim.getWorld().playSound(at, Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.5f, 1.9f);
        victim.getWorld().playSound(at, Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1, 1.2f);
        victim.getWorld().spawnParticle(Particle.CRIT, at, 12, 0.2, 0.2, 0.2, 0.3);

        // Una flecha parada no aturde a nadie: quien la tiró está lejos.
        if (source instanceof Projectile || !(source instanceof LivingEntity attacker)) {
            return;
        }
        int ticks = rules().staggerTicks();
        if (ticks > 0) {
            if (attacker instanceof Player player) {
                engine.stagger(player, ticks);
                lang.send(player, "defense.parried");
            }
            attacker.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 2, false, false, true));
            Vector from = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
            if (from.lengthSquared() > 1e-6) {
                attacker.knockback(0.6, from.getX(), from.getZ());
            }
        }
        openCounter(victim, "defense.parry");
    }

    private void breakGuard(Player victim, ItemStack item) {
        if (!victim.isOnline() || victim.isDead()) {
            return;
        }
        victim.setCooldown(item, rules().breakCooldownTicks());
        victim.clearActiveItem();
        if (rules().breakSlownessTicks() > 0) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, rules().breakSlownessTicks(), 1,
                    false, false, true));
        }
        victim.getWorld().playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1, 1);
        victim.sendActionBar(lang.component("defense.guard_broken"));
    }

    private void openCounter(Player player, String message) {
        if (rules().counterWindowTicks() > 0 && engine.controls(player)) {
            engine.openCounter(player, rules().counterWindowTicks());
            player.sendActionBar(lang.component(message));
        }
    }

    // ============ Esquiva ============

    /** Cambiaron las teclas de movimiento. */
    public void input(Player player, Input input) {
        CombatSettings.Dodge dodge = rules().dodge();
        if (!dodge.enabled()) {
            return;
        }
        Defender.Side side = defender(player).input(input.isLeft(), input.isRight(), input.isBackward(),
                engine.now(), dodge.doubleTapTicks());
        if (side != null) {
            dodge(player, side, dodge);
        }
    }

    private void dodge(Player player, Defender.Side side, CombatSettings.Dodge dodge) {

        Defender defender = defender(player);
        if (!engine.controls(player) || !canMove(player, dodge) || !engine.freeToDodge(player)
                || !defender.ready(engine.now())) {
            return;
        }
        boolean free = player.getGameMode() == GameMode.CREATIVE;
        double cost = dodge.stamina() * weapons.held(player)
                .map(w -> engine.mastery().cost(player, w.family().id(), Bonus.DODGE)).orElse(1.0);
        if (!free && engine.stamina().value(player) < cost) {
            player.playSound(player, Sound.ENTITY_PLAYER_BREATH, SoundCategory.PLAYERS, 0.6f, 0.8f);
            return;
        }
        if (!new CombatDodgeEvent(player, side).callEvent()) {
            return;
        }

        engine.dodged(player);
        defender.dodge(engine.now(), dodge.cooldownTicks(), dodge.invulnerableTicks());
        if (!free && cost > 0) {
            engine.stamina().spend(player, cost);
        }
        player.setVelocity(side.direction(player.getYaw()).multiply(dodge.strength()).setY(dodge.lift()));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 0.6f,
                1.4f);
        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.1, 0), 6, 0.2, 0.05, 0.2,
                0.02);
    }

    private static boolean canMove(Player player, CombatSettings.Dodge dodge) {
        return !player.isDead() && !player.isHandRaised() && !player.isInsideVehicle() && !player.isGliding()
                && !player.isSwimming() && !player.isFlying() && !player.isSleeping()
                && (dodge.inAir() || ((Entity) player).isOnGround());
    }

    private void perfectDodge(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE,
                SoundCategory.PLAYERS, 1, 1.6f);
        if (rules().dodge().perfectCounter()) {
            openCounter(player, "defense.perfect_dodge");
        }
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
