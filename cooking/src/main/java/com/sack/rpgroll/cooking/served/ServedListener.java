package com.sack.rpgroll.cooking.served;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Interaction;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Agachado, clic derecho encima de una mesa sirve. De pie, sobre el plato: clic derecho come y clic izquierdo recoge. */
public final class ServedListener implements Listener {

    private final ServedService service;
    private final Predicate<Block> taken;
    private final Consumer<Runnable> nextTick;

    /** @param taken si ese bloque no hace de mesa: se abre, es una estación o tiene un cultivo */
    public ServedListener(ServedService service, Predicate<Block> taken, Consumer<Runnable> nextTick) {
        this.service = service;
        this.taken = taken;
        this.nextTick = nextTick;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getItem() == null
                || e.getBlockFace() != BlockFace.UP || !e.getPlayer().isSneaking() && !service.feast(e.getItem()) || taken.test(e.getClickedBlock())
                || taken.test(e.getClickedBlock().getRelative(BlockFace.UP))) {
            return;
        }
        switch (service.serve(e.getPlayer(), e.getClickedBlock(), e.getItem())) {
            case OK, DENIED, FULL -> e.setCancelled(true);
            case NO_ROOM, NOT_FOOD -> { } // como si el plugin no estuviera: agachado también se come
        }
    }

    /** Con un banquete en la mano no pasa nada al pulsar al aire: se dice dónde va. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onAir(PlayerInteractEvent e) {
        if (e.getAction() == Action.RIGHT_CLICK_AIR && e.getHand() == EquipmentSlot.HAND && e.getItem() != null && service.feast(e.getItem())) {
            service.hint(e.getPlayer());
        }
    }

    /**
     * Si lo servido no hace nada en el cliente, como comida sin hambre, el mismo clic prueba después con la otra mano: una antorcha
     * taparía el plato. Un clic al aire ya llega cancelado, y también cuenta.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSameClick(PlayerInteractEvent e) {
        if (e.getAction().isRightClick() && service.serving(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * También si llega cancelado: WorldGuard no deja a las visitas tocar entidades en un terreno, y servir es invitar. Quien no
     * quiera, tiene {@code served.eat: trusted}; recoger lo decide siempre el dueño del terreno.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Interaction dish && ServedDisplays.isDish(dish)) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND) {
                service.eat(e.getPlayer(), dish);
            }
        }
    }

    /** Pegar a una Interaction ya llega cancelado: no se puede atacar. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (e.getAttacked() instanceof Interaction dish && ServedDisplays.isDish(dish)) {
            e.setCancelled(true);
            service.take(e.getPlayer(), dish);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        service.load(e.getEntities());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        if (e.getCause() != EntityRemoveEvent.Cause.UNLOAD) {
            service.gone(e.getEntity());
            if (ServedDisplays.isDrawing(e.getEntity()) && e.getEntity().getVehicle() instanceof Interaction dish) {
                nextTick.accept(() -> service.redraw(dish));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        changed(List.of(e.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        changed(List.of(e.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        changed(e.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent e) {
        changed(e.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) {
        List<Block> blocks = moved(e.getBlocks(), e.getDirection());
        blocks.add(e.getBlock().getRelative(e.getDirection())); // la cabeza del pistón
        changed(blocks);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPiston(BlockPistonRetractEvent e) {
        changed(moved(e.getBlocks(), e.getDirection()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        changed(List.of(e.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        changed(List.of(e.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        changed(List.of(e.getBlock()));
    }

    private static List<Block> moved(List<Block> blocks, BlockFace direction) {
        List<Block> out = new ArrayList<>(blocks);
        blocks.forEach(b -> out.add(b.getRelative(direction)));
        return out;
    }

    /** Un tick después ya se ve cómo quedó. Cada bloque puede ser la mesa, o tapar lo que hay en la de abajo. */
    private void changed(List<Block> blocks) {
        List<Block> copy = List.copyOf(blocks);
        nextTick.accept(() -> copy.forEach(block -> {
            service.check(block);
            service.check(block.getRelative(BlockFace.DOWN));
        }));
    }
}
