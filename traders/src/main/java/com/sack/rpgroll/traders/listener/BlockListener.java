package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.gui.BoardMenu;
import com.sack.rpgroll.traders.gui.StallMenu;
import com.sack.rpgroll.traders.gui.TradersMenus;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.stall.Stall;
import com.sack.rpgroll.traders.stall.StallChests;
import com.sack.rpgroll.traders.stall.StallService;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Optional;

/** El tablero, el campamento y el puesto en el mundo. Solo los rompe un jugador (el puesto, su dueño), y dan su objeto. */
public final class BlockListener implements Listener {

    private final TradersServices s;
    private final PlacedBlocks blocks;
    private final StallService stalls;

    public BlockListener(TradersServices s, PlacedBlocks blocks, StallService stalls) {
        this.s = s;
        this.blocks = blocks;
        this.stalls = stalls;
    }

    /** Vacío si no es nuestro o si su objeto ya no está en items.yml: entonces es un bloque cualquiera. */
    private Optional<OwnItemDef> at(Block b) {
        return blocks.at(b).flatMap(s.own()::def);
    }

    /** ¿Hay un campamento encendido a {@code radius} bloques? Si el bloque no es de los que se apagan, cuenta siempre. */
    public boolean camp(Location at, int radius) {
        return blocks.any(at, radius, (id, b) -> s.own().def(id).filter(d -> d.kind() == OwnKind.CAMP).isPresent()
                && !(b.getBlockData() instanceof Lightable l && !l.isLit()));
    }

    /** Los demás objetos no se ponen: como bloque perderían su marca. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (OwnItems.id(event.getItemInHand()).isEmpty()) {
            return;
        }
        OwnItemDef def = s.own().of(event.getItemInHand()).orElse(null);
        if (def == null || !def.kind().placeable()) {
            event.setCancelled(true);
        } else if (def.kind() == OwnKind.POST) {
            stalls.refuse(event.getPlayer()).ifPresent(why -> {
                event.setCancelled(true);
                s.lang().send(event.getPlayer(), why, "max", stalls.max());
            });
        } else if (def.kind() == OwnKind.CHEST) {
            stalls.refuseChest(event.getPlayer(), event.getBlockPlaced()).ifPresent(why -> {
                event.setCancelled(true);
                s.lang().send(event.getPlayer(), why);
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaced(BlockPlaceEvent event) {
        // canBuild: la protección del inicio deshace la colocación sin cancelar el evento.
        if (event.canBuild()) {
            s.own().of(event.getItemInHand()).filter(d -> d.kind().placeable()).ifPresent(d -> {
                Player player = event.getPlayer();
                blocks.put(event.getBlockPlaced(), d.id());
                if (d.kind() == OwnKind.POST) {
                    stalls.place(player, event.getBlockPlaced(), player.getLocation().getYaw());
                    s.lang().send(player, "stall.placed");
                } else if (d.kind() == OwnKind.CHEST) {
                    stalls.placeChest(player, event.getBlockPlaced());
                    s.lang().send(player, "stall.chest_placed");
                }
            });
        }
    }

    /** El puesto de otro no se toca, y el propio se quita después que su cofre. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreaking(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Optional<Stall> stall = stalls.at(event.getBlock());
        if (stall.or(() -> stalls.ofChest(event.getBlock())).filter(x -> !mayTouch(player, x)).isPresent()) {
            event.setCancelled(true);
            s.lang().send(player, "stall.not_yours");
        } else if (stall.filter(x -> x.chest() != null).isPresent()) {
            event.setCancelled(true);
            s.lang().send(player, "stall.chest_first");
        }
    }

    private static boolean mayTouch(Player player, Stall stall) {
        return stall.owner().equals(player.getUniqueId()) || player.hasPermission("rpgtraders.admin.stalls");
    }

    /** En MONITOR aunque cambie lo que suelta: si alguien lo cancelara después, el objeto saldría con el bloque en pie. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block b = event.getBlock();
        OwnItemDef def = at(b).orElse(null);
        blocks.remove(b);
        stalls.at(b).ifPresent(stalls::remove);
        stalls.ofChest(b).ifPresent(stalls::removeChest);
        if (def == null) {
            return;
        }
        if (def.kind() == OwnKind.CHEST) {
            StallChests.spill(b);
        }
        if (event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), s.own().create(def.id()).orElseThrow());
        }
        event.setDropItems(false);
    }

    // LOWEST y sin mirar si una protección lo negó: abrir un tablero no cambia nada del mundo, y el de un pueblo protegido
    // tiene que servir a quien pase.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        Block b = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || b == null || player.isSneaking() && event.getItem() != null) {
            return;
        }
        OwnItemDef def = at(b).filter(d -> d.kind().placeable() && d.kind() != OwnKind.CAMP).orElse(null);
        // El cofre se abre como el barril que es, si se puede.
        if (def == null || def.kind() == OwnKind.CHEST && stalls.ofChest(b).filter(x -> !mayTouch(player, x)).isEmpty()) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (def.kind() == OwnKind.CHEST) {
            s.lang().send(player, "stall.not_yours");
            return;
        }
        if (def.kind() == OwnKind.POST) {
            stalls.at(b).ifPresent(stall -> StallMenu.enter(player, s, stall));
            return;
        }
        BoardDef board = s.contracts().settings().boards().get(def.board());
        if (board == null) {
            s.lang().send(player, "command.unknown_board", "board", def.board());
        } else {
            new BoardMenu(player, s, board, null).open();
        }
    }

    /** El puesto es un barril, pero no guarda nada: lo que metiera una tolva no lo podría sacar nadie. Del cofre no saca. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent event) {
        Block from = block(event.getSource());
        Block to = block(event.getDestination());
        if (from != null && (stalls.at(from).isPresent() || stalls.ofChest(from).isPresent())
                || to != null && stalls.at(to).isPresent()) {
            event.setCancelled(true);
        }
    }

    /** El cofre se abre como el barril que es: el fondo dibujado va en el título. */
    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Block b = block(event.getInventory());
        if (b != null && event.getPlayer() instanceof Player player) {
            at(b).filter(d -> d.kind() == OwnKind.CHEST).flatMap(d -> TradersMenus.chestTitle(player, s, d.name()))
                    .ifPresent(event::titleOverride);
        }
    }

    private static Block block(Inventory inventory) {
        Location at = inventory.getLocation();
        return at == null ? null : at.getBlock();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> at(b).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> at(b).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        keep(event, List.of(event.getBlock()));
    }

    /** El wither, los endermans y demás. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        keep(event, List.of(event.getBlock()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        keep(event, event.getBlocks());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent event) {
        keep(event, event.getBlocks());
    }

    private void keep(Cancellable event, List<Block> changing) {
        if (changing.stream().anyMatch(b -> at(b).isPresent())) {
            event.setCancelled(true);
        }
    }
}
