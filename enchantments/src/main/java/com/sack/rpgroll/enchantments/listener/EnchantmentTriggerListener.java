package com.sack.rpgroll.enchantments.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.enchantments.condition.ConditionContext;
import com.sack.rpgroll.enchantments.condition.ConditionEvaluator;
import com.sack.rpgroll.enchantments.condition.Formula;
import com.sack.rpgroll.enchantments.core.Ability;
import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantEffect;
import com.sack.rpgroll.enchantments.core.EnchantEffectType;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.core.Trigger;
import com.sack.rpgroll.enchantments.effect.EffectContext;
import com.sack.rpgroll.enchantments.effect.EnchantEffectExecutor;
import com.sack.rpgroll.enchantments.item.EnchantmentItem;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;

import io.papermc.paper.event.player.PlayerShieldDisableEvent;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Traduce eventos de Bukkit/Paper a {@link Trigger}s del sistema de
 * encantamientos: por cada trigger, revisa todos los ítems relevantes que
 * el jugador tiene puestos (mano principal, secundaria y armadura) y, por
 * cada encantamiento que declare ese trigger, evalúa probabilidad,
 * condiciones y finalmente ejecuta sus efectos.
 * <p>
 * Cada efecto recibe además el evento, el ítem encantado y su ranura: los de
 * herramienta solo actúan si el ítem está en la mano principal.
 */
public class EnchantmentTriggerListener implements Listener {

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Set<EquipmentSlot> ARMOR = EnumSet.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** Lo que se hace con la mano principal: un arma o herramienta en la otra mano no participa. */
    private static final Set<Trigger> MAIN_HAND_ONLY = EnumSet.of(Trigger.PLAYER_ATTACK, Trigger.BLOCK_BREAK,
            Trigger.BLOCK_DROP, Trigger.BLOCK_INTERACT, Trigger.ENTITY_KILL, Trigger.RIGHT_CLICK, Trigger.LEFT_CLICK);

    private static final int MAX_KILL_DEPTH = 3;

    /** Jugador → encantamiento y habilidad → momento en que vuelve a estar listo. */
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    private final EnchantmentManager manager;
    private final EnchantmentItem enchantmentItem;
    private final ConditionEvaluator conditionEvaluator;
    private final EnchantEffectExecutor effectExecutor;

    public EnchantmentTriggerListener(
            EnchantmentManager manager,
            EnchantmentItem enchantmentItem,
            ConditionEvaluator conditionEvaluator,
            EnchantEffectExecutor effectExecutor) {

        this.manager = manager;
        this.enchantmentItem = enchantmentItem;
        this.conditionEvaluator = conditionEvaluator;
        this.effectExecutor = effectExecutor;
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {

        LivingEntity target = event.getEntity() instanceof LivingEntity living ? living : null;

        if (event.getDamager() instanceof Player attacker) {

            // Solo golpes: las espinas y las explosiones también llegan con el jugador como autor.
            if (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                    || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
                handleTrigger(Trigger.PLAYER_ATTACK, attacker, target, event);
            }

        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter && !shooter.equals(target)) {
            handleProjectile(Trigger.PROJECTILE_HIT, projectile, shooter, target, event, null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileLand(ProjectileHitEvent event) {
        if (event.getHitBlock() != null && event.getEntity().getShooter() instanceof Player shooter) {
            handleProjectile(Trigger.PROJECTILE_LAND, event.getEntity(), shooter, null, event,
                    event.getEntity().getLocation());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player shooter && event.getProjectile() instanceof Projectile) {
            handleShoot(shooter, event.getBow(), event.getHand(), event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onThrow(PlayerLaunchProjectileEvent event) {
        if (event.getProjectile() instanceof Trident) {
            handleShoot(event.getPlayer(), event.getItemStack(), EquipmentSlot.HAND, event);
        }
    }

    /**
     * El golpe que lo mataría, ya con la armadura y la absorción descontadas. Con un tótem en la mano
     * decide el tótem, y al vacío o a un /kill no se sobrevive.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatalDamage(EntityDamageEvent event) {

        if (!manager.uses(Trigger.FATAL_DAMAGE) || !(event.getEntity() instanceof Player victim)
                || event.getFinalDamage() < victim.getHealth()
                || event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.KILL
                || victim.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || victim.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) {
            return;
        }

        handleTrigger(Trigger.FATAL_DAMAGE, victim, attacker(event), event);
    }

    private static LivingEntity attacker(EntityDamageEvent event) {

        if (event instanceof EntityDamageByEntityEvent byEntity) {
            if (byEntity.getDamager() instanceof LivingEntity living) {
                return living;
            }
            if (byEntity.getDamager() instanceof Projectile projectile
                    && projectile.getShooter() instanceof LivingEntity shooter) {
                return shooter;
            }
        }

        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        LivingEntity source = attacker(event);

        if (blockedByShield(victim, event)) {
            handleTrigger(Trigger.SHIELD_BLOCK, victim, source, event);
        }

        handleTrigger(Trigger.ENTITY_DAMAGE, victim, source, event);
    }

    /**
     * El escudo paró el golpe. BLOCKING sigue siendo la forma en que Paper
     * cuenta lo que quita el escudo, aunque esté marcado como obsoleto.
     */
    @SuppressWarnings("deprecation")
    private static boolean blockedByShield(Player victim, EntityDamageEvent event) {
        return victim.isBlocking()
                && event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                && event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0;
    }

    @EventHandler(ignoreCancelled = true)
    public void onShieldDisable(PlayerShieldDisableEvent event) {
        LivingEntity source = event.getDamager() instanceof LivingEntity living ? living : null;
        handleTrigger(Trigger.SHIELD_DISABLE, event.getPlayer(), source, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        // Lo rompe una máquina (la cantera) en nombre de su dueño: no es trabajo del jugador.
        if (event instanceof MachineBreakEvent) {
            return;
        }

        handleTrigger(Trigger.BLOCK_BREAK, event.getPlayer(), null, event);
    }

    /** HIGHEST: detrás de la autofundición y de lo que añadan otros, sobre el botín definitivo. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockDrop(BlockDropItemEvent event) {
        handle(Trigger.BLOCK_DROP, event.getPlayer(), null, event,
                event.getBlock().getLocation().add(0.5, 0.5, 0.5));
    }

    @EventHandler
    public void onClick(PlayerInteractEvent event) {

        // Un clic al aire llega "cancelado" de fábrica: se mira solo si alguien negó usar el ítem.
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        if (event.getAction().isLeftClick()) {
            handleTrigger(Trigger.LEFT_CLICK, event.getPlayer(), null, event);
            return;
        }

        boolean opensBlock = event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()
                && !event.getPlayer().isSneaking();

        if (event.getAction().isRightClick() && !opensBlock) {
            handleTrigger(Trigger.RIGHT_CLICK, event.getPlayer(), null, event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            handleTrigger(Trigger.SNEAK, event.getPlayer(), null, event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSprint(PlayerToggleSprintEvent event) {
        if (event.isSprinting()) {
            handleTrigger(Trigger.SPRINT, event.getPlayer(), null, event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH) {
            handle(Trigger.FISH, event.getPlayer(), null, event, event.getHook().getLocation());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        handleTrigger(Trigger.CONSUME, event.getPlayer(), null, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player && (event.getAction() == EntityPotionEffectEvent.Action.ADDED
                || event.getAction() == EntityPotionEffectEvent.Action.CHANGED)) {
            handleTrigger(Trigger.POTION_GAIN, player, null, event);
        }
    }

    /** Solo el ítem que se gasta, no todo el equipo. */
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {

        if (!manager.uses(Trigger.ITEM_DAMAGE)) {
            return;
        }

        for (EquipmentSlot slot : SLOTS) {
            if (event.getItem().equals(event.getPlayer().getInventory().getItem(slot))) {
                runItem(Trigger.ITEM_DAMAGE, event.getPlayer(), null, event.getItem(), slot, event, null, false);
                break;
            }
        }

        effectExecutor.flush();
    }

    /** Cada segundo: los PASSIVE y, al final, los atributos que dan o dejan de dar. */
    public void tickPassive() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isDead() && player.getGameMode() != GameMode.SPECTATOR) {
                handleTrigger(Trigger.PASSIVE, player, null, null);
            }
            effectExecutor.attributes().settle(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {

        effectExecutor.attributes().forget(event.getPlayer());

        // Las recargas a medias se quedan: si no, salir y volver a entrar las saltaría.
        long now = System.currentTimeMillis();
        Map<String, Long> mine = cooldowns.get(event.getPlayer().getUniqueId());

        if (mine != null) {
            mine.values().removeIf(until -> until <= now);
            if (mine.isEmpty()) {
                cooldowns.remove(event.getPlayer().getUniqueId());
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY || event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        handleTrigger(Trigger.BLOCK_INTERACT, event.getPlayer(), null, event);
    }

    @EventHandler
    public void onExpChange(PlayerExpChangeEvent event) {

        if (event.getAmount() > 0) {
            handleTrigger(Trigger.EXP_PICKUP, event.getPlayer(), null, event);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        handleTrigger(Trigger.PLAYER_JUMP, event.getPlayer(), null, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {

        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        handleTrigger(Trigger.PLAYER_MOVE, event.getPlayer(), null, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {

        Player player = event.getEntity();
        handleTrigger(Trigger.PLAYER_DEATH, player, player.getKiller(), event);

        if (!manager.uses(Trigger.PLAYER_DEATH)) {
            return;
        }

        // El vínculo guarda el ítem esté donde esté en el inventario, no solo en la mano.
        ItemStack[] storage = player.getInventory().getStorageContents();

        for (int i = 0; i < storage.length; i++) {
            if (storage[i] != null && i != player.getInventory().getHeldItemSlot()) {
                runItem(Trigger.PLAYER_DEATH, player, null, storage[i], null, event, null, true);
            }
        }
    }

    /** HIGH: con el botín que añaden otros módulos ya puesto. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityKill(EntityDeathEvent event) {

        if (!(event.getEntity().getKiller() instanceof Player killer) || killer.equals(event.getEntity())
                || effectExecutor.combat().isSummoned(event.getEntity())) {
            return;
        }

        handleTrigger(Trigger.ENTITY_KILL, killer, event.getEntity(), event);
    }

    // ------------------------------------------------------------------ a quién le toca

    /** Con un proyectil cuentan el arma que lo disparó (aunque ya no esté en la mano) y la armadura. */
    private void handleProjectile(Trigger trigger, Projectile projectile, Player shooter, LivingEntity target,
                                  Event event, Location at) {

        if (!manager.uses(trigger) || ignoredNow(trigger, shooter)) {
            return;
        }

        ItemStack weapon = projectile instanceof Trident trident ? trident.getItemStack()
                : projectile instanceof AbstractArrow arrow ? arrow.getWeapon() : null;

        if (weapon != null) {
            runItem(trigger, shooter, target, weapon, null, event, at, false);
        }

        runArmor(trigger, shooter, target, event, at);
        effectExecutor.flush();
    }

    private void handleShoot(Player shooter, ItemStack weapon, EquipmentSlot hand, Event event) {

        if (!manager.uses(Trigger.PROJECTILE_SHOOT) || ignoredNow(Trigger.PROJECTILE_SHOOT, shooter)) {
            return;
        }

        if (weapon != null) {
            runItem(Trigger.PROJECTILE_SHOOT, shooter, null, weapon, hand, event, null, false);
        }

        runArmor(Trigger.PROJECTILE_SHOOT, shooter, null, event, null);
        effectExecutor.flush();
    }

    private void runArmor(Trigger trigger, Player player, LivingEntity target, Event event, Location at) {
        for (EquipmentSlot slot : ARMOR) {
            runItem(trigger, player, target, player.getInventory().getItem(slot), slot, event, at, false);
        }
    }

    private void handleTrigger(Trigger trigger, Player player, LivingEntity target, Event event) {
        handle(trigger, player, target, event, null);
    }

    private void handle(Trigger trigger, Player player, LivingEntity target, Event event, Location at) {

        if (!manager.uses(trigger) || ignoredNow(trigger, player)) {
            return;
        }

        for (EquipmentSlot slot : SLOTS) {
            runItem(trigger, player, target, player.getInventory().getItem(slot), slot, event, at, false);
        }

        effectExecutor.flush();
    }

    /**
     * Mientras actúa un encantamiento, lo que provoque (su daño, sus flechas, sus pociones) no dispara
     * otros del mismo jugador: un "al golpear, daña" se llamaría a sí mismo sin fin. Sí cuentan los
     * bloques de un área y las bajas, estas con un tope para que una explosión en cadena no se desboque.
     */
    private boolean ignoredNow(Trigger trigger, Player player) {

        int depth = effectExecutor.depth(player);

        return depth > 0 && switch (trigger) {
            case BLOCK_BREAK, BLOCK_DROP, ITEM_DAMAGE, FATAL_DAMAGE, PLAYER_DEATH -> false;
            case ENTITY_KILL -> depth > MAX_KILL_DEPTH;
            default -> true;
        };
    }

    /**
     * Si el ítem hace algo en esa ranura. Una armadura en la mano no protege y una espada en la mano
     * secundaria no golpea; repararse y guardarse al morir valen en cualquiera.
     */
    static boolean works(CustomEnchantment enchantment, EquipmentSlot natural, EquipmentSlot slot, Trigger trigger) {

        if (slot == null || trigger == Trigger.EXP_PICKUP || trigger == Trigger.ITEM_DAMAGE
                || trigger == Trigger.PLAYER_DEATH) {
            return true;
        }

        if (!enchantment.extras().slots().isEmpty()) {
            return enchantment.extras().slots().contains(slot);
        }

        if (slot == EquipmentSlot.HAND) {
            return !ARMOR.contains(natural);
        }

        if (slot == EquipmentSlot.OFF_HAND) {
            return natural == EquipmentSlot.OFF_HAND
                    || !ARMOR.contains(natural) && !MAIN_HAND_ONLY.contains(trigger);
        }

        return true;
    }

    /** {@code keepOnly}: el ítem va guardado en el inventario y solo cuenta su KEEP_ITEM. */
    private void runItem(Trigger trigger, Player player, LivingEntity target, ItemStack item, EquipmentSlot slot,
                         Event event, Location at, boolean keepOnly) {

        if (item == null || item.getType().isAir()) {
            return;
        }

        enchantmentItem.getAll(item).forEach((id, level) -> manager.get(id).ifPresent(enchantment -> {

            if (!works(enchantment, item.getType().getEquipmentSlot(), slot, trigger)) {
                return;
            }

            var abilities = manager.abilities(id);
            Map<String, Double> data = enchantment.dataFor(level);

            for (int i = 0; i < abilities.size(); i++) {

                Ability ability = abilities.get(i);

                if (!ability.triggers().contains(trigger)) {
                    continue;
                }

                List<EnchantEffect> effects = !keepOnly ? ability.effects() : ability.effects().stream()
                        .filter(effect -> effect.type() == EnchantEffectType.KEEP_ITEM).toList();

                if (!effects.isEmpty()) {
                    run(ability, effects, new EffectContext(player, target, level, data, item, slot, event, at,
                            id + "/" + i + "/" + slot),
                            // La recarga es del encantamiento, no de cada pieza; lo pasivo sí va por pieza.
                            trigger == Trigger.PASSIVE ? id + "/" + i + "/" + slot : id + "/" + i);
                }
            }
        }));
    }

    private void run(Ability ability, List<EnchantEffect> effects, EffectContext context, String cooldownKey) {

        UUID id = context.player().getUniqueId();
        long now = System.currentTimeMillis();

        if (cooldowns.getOrDefault(id, Map.of()).getOrDefault(cooldownKey, 0L) > now) {
            return;
        }

        ConditionContext values = context.conditions();
        double chance = Formula.eval(ability.chance(), name -> ConditionEvaluator.number(name, values));

        if (Math.random() * 100 >= (Double.isNaN(chance) ? 100 : chance)
                || !conditionEvaluator.evaluateAll(ability.conditions(), values)) {
            return;
        }

        double cooldown = Formula.eval(ability.cooldown(), name -> ConditionEvaluator.number(name, values));

        if (cooldown > 0) {
            cooldowns.computeIfAbsent(id, key -> new HashMap<>()).put(cooldownKey, now + (long) (cooldown * 1000));
        }

        effectExecutor.execute(effects, context);
    }

}
