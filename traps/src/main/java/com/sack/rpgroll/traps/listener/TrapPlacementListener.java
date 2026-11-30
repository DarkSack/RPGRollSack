package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.access.Allies;
import com.sack.rpgroll.traps.access.CamouflageRules;
import com.sack.rpgroll.traps.access.PlacementRules;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.engine.TriggerContext;
import com.sack.rpgroll.traps.item.TrapItem;
import com.sack.rpgroll.traps.item.TrapItemConfig;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import org.bukkit.GameMode;
import org.bukkit.Location;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/**
 * Trampas de jugador como bloques: colocar el ítem la registra con su dueño y las cargas del ítem; el dueño o un
 * aliado la camufla con Mayús + clic derecho y un bloque en la mano, y al romperla la recoge. Un intruso que la rompe la
 * dispara (si está armada) y no se lleva nada.
 */
public class TrapPlacementListener implements Listener {

    public static final String LIMIT_BYPASS = "rpgrolltraps.limit.bypass";

    private final Plugin plugin;
    private final TrapManager trapManager;
    private final PlacedTrapManager placedTrapManager;
    private final TrapEngine engine;
    private final LangManager lang;

    public TrapPlacementListener(Plugin plugin, TrapManager trapManager, PlacedTrapManager placedTrapManager,
                                 TrapEngine engine, LangManager lang) {
        this.plugin = plugin;
        this.trapManager = trapManager;
        this.placedTrapManager = placedTrapManager;
        this.engine = engine;
        this.lang = lang;
    }

    /** Rechazos antes de colocar; cancelar deja el ítem en la mano, sin gastarlo. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceCheck(BlockPlaceEvent event) {

        String trapId = TrapItem.trapIdOf(plugin, event.getItemInHand());
        if (trapId == null) {
            return;
        }

        Player player = event.getPlayer();
        int max = plugin.getConfig().getInt("players.max-traps-per-player", 8);

        PlacementRules.check(isPlaceable(trapId),
                        placedTrapManager.findAt(event.getBlock().getLocation()).isPresent(),
                        placedTrapManager.countOwnedBy(player.getUniqueId()), max, player.hasPermission(LIMIT_BYPASS))
                .ifPresent(key -> {
                    event.setCancelled(true);
                    lang.send(player, key, "max", max);
                });
    }

    /** En MONITOR: si otro plugin cancela la colocación después, no queda una trampa sin bloque. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {

        ItemStack item = event.getItemInHand();
        String trapId = TrapItem.trapIdOf(plugin, item);
        if (trapId == null || !isPlaceable(trapId)) {
            return;
        }

        PlacedTrap placed = placedTrapManager.addPoint(trapId, event.getBlock().getLocation(),
                TrapItem.chargesOf(plugin, item));
        placedTrapManager.update(placed.withOwner(event.getPlayer().getUniqueId()));
        lang.send(event.getPlayer(), "trap.place.ok");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCamouflage(PlayerInteractEvent event) {

        Block block = event.getClickedBlock();
        ItemStack hand = event.getItem();

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || block == null
                || hand == null || !hand.getType().isBlock()) {
            return;
        }

        Optional<PlacedTrap> found = placedTrapManager.findAt(block.getLocation());
        Player player = event.getPlayer();

        // Ante un extraño no se delata: el clic sigue como en cualquier bloque.
        if (found.isEmpty() || !found.get().isOwned() || !Allies.isAlly(found.get().owner(), player.getUniqueId())) {
            return;
        }

        PlacedTrap placed = found.get();
        Material material = hand.getType();
        CamouflageRules.Outcome outcome = CamouflageRules.decide(player.isSneaking(), hand.hasItemMeta(),
                camouflageAllowed(material));

        if (outcome == CamouflageRules.Outcome.VANILLA) {
            return;
        }

        event.setCancelled(true);

        if (outcome == CamouflageRules.Outcome.INVALID) {
            lang.send(player, "trap.camouflage.invalid");
            return;
        }

        // En creativo ni se paga ni se devuelve: si no, se crearían bloques de la nada.
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack held = player.getInventory().getItemInMainHand();
            held.setAmount(held.getAmount() - 1);
            if (placed.camouflage() != null) {
                player.getInventory().addItem(new ItemStack(placed.camouflage())).values()
                        .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            }
        }

        boolean shown = camouflage(placed, block, material);
        lang.send(player, shown ? "trap.camouflage.ok" : "trap.camouflage.pending",
                "block", Component.translatable(material));
    }

    /** Guarda el camuflaje; el bloque solo cambia ya si está armada (si no, al rearmarse). */
    boolean camouflage(PlacedTrap placed, Block block, Material material) {

        placedTrapManager.update(placed.withCamouflage(material));

        if (placed.state() != TrapState.ARMED) {
            return false;
        }

        block.setType(material);
        return true;
    }

    /**
     * Antes de romper: una máquina (la cantera) no desarma ni dispara trampas de jugador, se la salta; y el dueño no
     * recoge una trampa cuya definición ya no existe (el ítem no se podría rehacer y se perdería).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakCheck(BlockBreakEvent event) {

        Optional<PlacedTrap> found = placedTrapManager.findAt(event.getBlock().getLocation());
        if (found.isEmpty() || !found.get().isOwned()) {
            return;
        }

        if (event instanceof MachineBreakEvent) {
            event.setCancelled(true);
            return;
        }

        PlacedTrap placed = found.get();
        if (Allies.isAlly(placed.owner(), event.getPlayer().getUniqueId()) && trapManager.get(placed.trapId()).isEmpty()) {
            event.setCancelled(true);
            lang.send(event.getPlayer(), "trap.place.unknown");
        }
    }

    /**
     * En MONITOR, cuando ya nadie la cancela (protección del terreno incluida). El bloque nunca suelta lo suyo:
     * el bloque del ítem o el camuflaje saldrían gratis encima del ítem.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {

        Optional<PlacedTrap> found = placedTrapManager.findAt(event.getBlock().getLocation());
        if (found.isEmpty() || !found.get().isOwned()) {
            return;
        }

        PlacedTrap placed = found.get();
        Player player = event.getPlayer();
        event.setDropItems(false);

        if (Allies.isAlly(placed.owner(), player.getUniqueId())) {

            Location dropAt = event.getBlock().getLocation().add(0.5, 0.5, 0.5);
            trapManager.get(placed.trapId()).ifPresent(def -> dropAt.getWorld().dropItemNaturally(dropAt,
                    TrapItem.create(plugin, def, lang, placed.chargesRemaining(), 1)));

            // En creativo el camuflaje no se pagó: no se devuelve.
            if (placed.camouflage() != null && player.getGameMode() != GameMode.CREATIVE) {
                dropAt.getWorld().dropItemNaturally(dropAt, new ItemStack(placed.camouflage()));
            }

            lang.send(player, "trap.place.picked_up");

        } else {
            // tryTrigger ya ignora las que no están armadas.
            engine.tryTrigger(placed, TriggerContext.of(player));
        }

        placedTrapManager.remove(placed.placementId());
    }

    private boolean isPlaceable(String trapId) {
        return trapManager.get(trapId).isPresent() && TrapItemConfig.placeableIds().contains(trapId);
    }

    private static boolean camouflageAllowed(Material material) {

        boolean isTrapBlock = TrapItemConfig.placeableIds().stream()
                .anyMatch(id -> TrapItemConfig.of(id).map(TrapItemConfig::block).orElse(null) == material);

        return CamouflageRules.allowed(material.isSolid(), material.isOccluding(), material.hasGravity(),
                material.createBlockData().createBlockState() instanceof TileState, isTrapBlock,
                material.isBurnable(), material == Material.TNT);
    }
}
