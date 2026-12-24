package com.sack.rpgroll.items.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.combat.MeleeHit;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.stat.Stats;
import com.sack.rpgroll.items.condition.ItemConditionContext;
import com.sack.rpgroll.items.condition.ItemConditionEvaluator;
import com.sack.rpgroll.items.core.ItemAbility;
import com.sack.rpgroll.items.core.ItemDefinition;
import com.sack.rpgroll.items.core.ItemTrigger;
import com.sack.rpgroll.items.durability.DurabilityService;
import com.sack.rpgroll.items.instance.ItemInstanceService;
import com.sack.rpgroll.items.core.ItemManager;
import com.sack.rpgroll.items.registry.ActionRegistry;
import com.sack.rpgroll.items.registry.ItemActionContext;
import com.sack.rpgroll.items.requirement.ItemRequirementChecker;
import com.sack.rpgroll.items.stat.ItemStatEngine;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Traduce eventos de Bukkit/Paper a triggers de ítem: ejecuta el
 * comportamiento fijo del ítem ({@code definition.actionsFor(trigger)}) y,
 * para RIGHT_CLICK/LEFT_CLICK, además evalúa sus habilidades activas
 * (cooldown propio + condiciones antes de ejecutar). También degrada
 * durabilidad en ENTITY_HIT/BLOCK_BREAK.
 */
public class ItemTriggerListener implements Listener {

    private final ItemManager itemManager;
    private final ItemInstanceService instanceService;
    private final ActionRegistry actionRegistry;
    private final ItemConditionEvaluator conditionEvaluator;
    private final DurabilityService durabilityService;
    private final ItemStatEngine statEngine;
    private final ItemRequirementChecker requirementChecker;
    private final LangManager langManager;

    private final Map<String, Long> abilityCooldowns = new HashMap<>();

    /**
     * Quién está dentro de su golpe y quién dentro del daño que recibe. Lo que hacen sus acciones (DAMAGE, EXPLOSION…)
     * lanza otro evento de daño: sin esto se dispararían a sí mismas sin fin y caería el servidor.
     */
    private final Set<UUID> hitting = new HashSet<>();
    private final Set<UUID> hurting = new HashSet<>();

    public ItemTriggerListener(
            ItemManager itemManager,
            ItemInstanceService instanceService,
            ActionRegistry actionRegistry,
            ItemConditionEvaluator conditionEvaluator,
            DurabilityService durabilityService,
            ItemStatEngine statEngine,
            ItemRequirementChecker requirementChecker,
            LangManager langManager) {

        this.itemManager = itemManager;
        this.instanceService = instanceService;
        this.actionRegistry = actionRegistry;
        this.conditionEvaluator = conditionEvaluator;
        this.durabilityService = durabilityService;
        this.statEngine = statEngine;
        this.requirementChecker = requirementChecker;
        this.langManager = langManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        // Paper lanza los clics al aire ya cancelados (no hay bloque): con ignoreCancelled no llegaba ninguno.
        if (event.useItemInHand() == Event.Result.DENY
                || event.getClickedBlock() != null && event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }

        ItemStack heldItem = event.getItem();

        if (event.getAction() == Action.PHYSICAL) {
            fireTrigger(ItemTrigger.PLAYER_INTERACT, event.getPlayer(), heldItem, null);
            return;
        }

        ItemTrigger trigger = switch (event.getAction()) {
            case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> ItemTrigger.RIGHT_CLICK;
            case LEFT_CLICK_AIR, LEFT_CLICK_BLOCK -> ItemTrigger.LEFT_CLICK;
            default -> null;
        };

        if (trigger != null) {
            fireTrigger(trigger, event.getPlayer(), heldItem, null, event.getHand());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityHit(EntityDamageByEntityEvent event) {

        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }

        LivingEntity target = event.getEntity() instanceof LivingEntity living ? living : null;
        ItemStack weapon = attacker.getInventory().getItemInMainHand();

        if (!hitting.add(attacker.getUniqueId())) {
            return;
        }
        try {
            fireTrigger(ItemTrigger.ENTITY_HIT, attacker, weapon, target);
        } finally {
            hitting.remove(attacker.getUniqueId());
        }

        applyWeaponDamageBonus(event, attacker);
        if (!MeleeHit.isExtraTarget(attacker, target)) {
            degradeIfApplicable(attacker, weapon);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        applyArmorDefenseReduction(event, victim);

        if (!hurting.add(victim.getUniqueId())) {
            return;
        }
        try {
            for (ItemStack armorPiece : victim.getInventory().getArmorContents()) {
                fireTrigger(ItemTrigger.PLAYER_DAMAGE, victim, armorPiece, null);
            }

            if (event instanceof EntityDamageByEntityEvent byEntity && blockedWithShield(event, victim)) {
                fireTrigger(ItemTrigger.SHIELD_BLOCK, victim, victim.getActiveItem(), attackerOf(byEntity.getDamager()));
            }
        } finally {
            hurting.remove(victim.getUniqueId());
        }
    }

    /**
     * Parado de verdad: el escudo en alto no basta (un golpe por la espalda
     * entra igual), tiene que restar el modificador de bloqueo o dejar el
     * golpe en nada.
     */
    @SuppressWarnings("deprecation")
    private static boolean blockedWithShield(EntityDamageEvent event, Player victim) {

        if (!victim.isBlocking()) {
            return false;
        }

        if (event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)) {
            return event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0;
        }

        return event.getFinalDamage() <= 0;
    }

    /** Quien pegó: la entidad, o quien disparó el proyectil. */
    private static LivingEntity attackerOf(Entity damager) {

        if (damager instanceof LivingEntity living) {
            return living;
        }

        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }

        return null;
    }

    @EventHandler
    public void onEntityKill(EntityDeathEvent event) {

        if (!(event.getEntity().getKiller() instanceof Player killer)) {
            return;
        }

        fireTrigger(ItemTrigger.ENTITY_KILL, killer, killer.getInventory().getItemInMainHand(), event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {

        // Lo rompe una máquina (la cantera) en nombre de su dueño: no es trabajo del jugador.
        if (event instanceof MachineBreakEvent) {
            return;
        }

        ItemStack tool = event.getPlayer().getInventory().getItemInMainHand();
        fireTrigger(ItemTrigger.BLOCK_BREAK, event.getPlayer(), tool, null);
        degradeIfApplicable(event.getPlayer(), tool);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        fireTrigger(ItemTrigger.BLOCK_PLACE, event.getPlayer(), event.getPlayer().getInventory().getItemInMainHand(),
                null);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        fireTrigger(ItemTrigger.PLAYER_DEATH, event.getEntity(), null, null);
        statEngine.clear(event.getEntity());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        fireTrigger(ItemTrigger.PLAYER_RESPAWN, event.getPlayer(), null, null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {

        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        fireTrigger(ItemTrigger.PLAYER_MOVE, event.getPlayer(), event.getPlayer().getInventory().getItemInMainHand(),
                null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        fireTrigger(ItemTrigger.PLAYER_JUMP, event.getPlayer(), event.getPlayer().getInventory().getBoots(), null);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            fireTrigger(ItemTrigger.PLAYER_SNEAK, event.getPlayer(),
                    event.getPlayer().getInventory().getItemInMainHand(), null);
        }
    }

    @EventHandler
    public void onSprint(PlayerToggleSprintEvent event) {
        if (event.isSprinting()) {
            fireTrigger(ItemTrigger.PLAYER_SPRINT, event.getPlayer(),
                    event.getPlayer().getInventory().getBoots(), null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        fireTrigger(ItemTrigger.CONSUME, event.getPlayer(), event.getItem(), null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onThrow(ProjectileLaunchEvent event) {

        if (!(event.getEntity().getShooter() instanceof Player thrower)) {
            return;
        }

        fireTrigger(ItemTrigger.THROW, thrower, thrower.getInventory().getItemInMainHand(), null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {

        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        fireTrigger(ItemTrigger.PICKUP, player, event.getItem().getItemStack(), null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        fireTrigger(ItemTrigger.DROP, event.getPlayer(), event.getItemDrop().getItemStack(), null);
    }

    // ============ Núcleo ============

    private void fireTrigger(ItemTrigger trigger, Player player, ItemStack item, LivingEntity target) {
        fireTrigger(trigger, player, item, target, EquipmentSlot.HAND);
    }

    private void fireTrigger(ItemTrigger trigger, Player player, ItemStack item, LivingEntity target, EquipmentSlot hand) {

        if (item == null || item.getType().isAir()) {
            return;
        }

        Optional<String> idOpt = instanceService.getId(item);
        if (idOpt.isEmpty()) {
            return;
        }

        Optional<ItemDefinition> definitionOpt = itemManager.get(idOpt.get());
        if (definitionOpt.isEmpty()) {
            return;
        }

        ItemDefinition definition = definitionOpt.get();
        ItemActionContext context = new ItemActionContext(player, item, definition, target, hand);

        actionRegistry.executeAll(definition.actionsFor(trigger), context);

        for (ItemAbility ability : definition.abilities()) {
            if (!ability.passive() && ability.trigger() == trigger) {
                tryActivateAbility(ability, player, context);
            }
        }
    }

    private void tryActivateAbility(ItemAbility ability, Player player, ItemActionContext context) {

        String cooldownKey = player.getUniqueId() + ":" + ability.id();
        long now = System.currentTimeMillis();
        Long expiry = abilityCooldowns.get(cooldownKey);

        if (expiry != null && expiry > now) {
            long remainingSeconds = (expiry - now) / 1000 + 1;
            langManager.send(player, "ability.cooldown", "ability", ability.displayName(),
                    "seconds", remainingSeconds);
            return;
        }

        // Los requisitos son para usar el ítem, no solo para llevarlo: sin ellos, sus habilidades no salen.
        List<String> unmet = requirementChecker.check(player, context.definition().requirements());
        if (!unmet.isEmpty()) {
            langManager.send(player, "equip.requirements_header", "item", context.definition().displayName());
            unmet.forEach(reason -> langManager.send(player, "equip.requirement_line", "reason", reason));
            return;
        }

        ItemConditionContext conditionContext = new ItemConditionContext(player, context.target());

        if (!conditionEvaluator.evaluateAll(ability.conditions(), conditionContext)) {
            return;
        }

        actionRegistry.executeAll(ability.actions(), context);
        abilityCooldowns.put(cooldownKey, now + ability.cooldownMillis());
    }

    private void degradeIfApplicable(Player player, ItemStack item) {

        if (item == null || item.getType().isAir()) {
            return;
        }

        instanceService.getId(item).flatMap(itemManager::get).ifPresent(definition -> {
            if (definition.durability().enabled()) {
                durabilityService.degrade(player, item, definition, definition.durability().degradePerUse());
            }
        });
    }

    private void applyWeaponDamageBonus(EntityDamageByEntityEvent event, Player attacker) {

        double damage = statEngine.getStat(attacker, "damage");
        double critChance = statEngine.getStat(attacker, "critical_chance");
        double critDamage = statEngine.getStat(attacker, "critical_damage");

        // Un ataque de RPGRoll-Combat suma el bono en proporción a lo fuerte que es.
        double bonus = damage * MeleeHit.scale(attacker, event.getEntity());

        if (critChance > 0 && Math.random() * 100 < critChance) {
            bonus += event.getDamage() * (critDamage / 100.0);
        }

        if (bonus > 0) {
            event.setDamage(event.getDamage() + bonus);
        }
    }

    private void applyArmorDefenseReduction(EntityDamageEvent event, Player victim) {

        double defense = statEngine.getStat(victim, "defense") * (1 - penetration(event))
                + statEngine.getStat(victim, "resistance");

        if (defense <= 0) {
            return;
        }

        double reduced = Math.max(0, event.getDamage() - defense);
        event.setDamage(reduced);
    }

    /** Parte de la armadura que ignora quien golpea, de 0 a 1. */
    private static double penetration(EntityDamageEvent event) {
        return event instanceof EntityDamageByEntityEvent hit && attackerOf(hit.getDamager()) instanceof Player attacker
                ? Math.clamp(Stats.bonus(attacker, Stats.ARMOR_PENETRATION), 0, 100) / 100 : 0;
    }

}
