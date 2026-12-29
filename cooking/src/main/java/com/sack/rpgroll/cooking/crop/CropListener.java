package com.sack.rpgroll.cooking.crop;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.model.ItemRef;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Lo que hacen los jugadores con las plantas, y lo que les hace el mundo. */
public final class CropListener implements Listener {

    private final CropService service;
    private final LangManager lang;
    private final BiConsumer<Player, Block> open;
    private final Predicate<Block> opens;

    /**
     * @param open  abre la ficha de la planta de ese bloque
     * @param opens si un clic en ese bloque hace algo por sí solo, como abrir un cofre
     */
    public CropListener(CropService service, LangManager lang, BiConsumer<Player, Block> open, Predicate<Block> opens) {
        this.service = service;
        this.lang = lang;
        this.open = open;
        this.opens = opens;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block clicked = e.getClickedBlock();
        // Las plantas bajas se pulsan mal: vale la cara de arriba de su tierra.
        Block soil = e.getBlockFace() == BlockFace.UP ? surface(clicked) : clicked;
        Optional<CropService.Spot> spot = service.at(clicked)
                .or(() -> e.getBlockFace() == BlockFace.UP ? service.at(soil.getRelative(BlockFace.UP)) : Optional.empty());
        if (spot.isPresent()) {
            use(e, spot.get());
            return;
        }
        CookingItems.id(e.getItem()).map(ItemRef::own).flatMap(service.kitchen().content()::cropOf)
                .ifPresent(crop -> sow(e, crop.bed() == Crop.Bed.WATER ? soil : clicked, crop));
    }

    /** El clic atraviesa el agua: quien pulsa el fondo quiere lo que hay encima. */
    private static Block surface(Block clicked) {
        Block above = clicked.getRelative(BlockFace.UP);
        return above.getType() == Material.WATER ? above : clicked;
    }

    private void use(PlayerInteractEvent e, CropService.Spot spot) {
        Player player = e.getPlayer();
        if (player.isSneaking() && e.isBlockInHand()) {
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        boolean food = CropService.foodOf(e.getItem()) != null;
        if (player.getGameMode() == GameMode.ADVENTURE && (spot.ready() || food)) {
            return; // como con los bloques: mirar sí, tocar no
        }
        if ((spot.ready() || food) && !service.allowed(player, spot.block())) {
            lang.send(player, "crop.denied");
        } else if (spot.ready()) {
            service.harvest(player, spot.block());
        } else if (food) {
            if (!service.feed(player, spot.block(), e.getItem())) {
                lang.send(player, "crop.no_effect");
            }
        } else if (e.getItem() == null) {
            open.accept(player, spot.block());
        }
    }

    private void sow(PlayerInteractEvent e, Block clicked, Crop crop) {
        boolean weed = CropService.WEEDS.contains(clicked.getType());
        Player player = e.getPlayer();
        if (!weed && (e.getBlockFace() != BlockFace.UP || opens.test(clicked)) || player.getGameMode() == GameMode.ADVENTURE
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        e.setCancelled(true);
        switch (service.plant(player, weed ? clicked.getRelative(BlockFace.DOWN) : clicked, crop, e.getItem())) {
            case OK -> {
                if (player.getGameMode() != GameMode.CREATIVE) {
                    e.getItem().setAmount(e.getItem().getAmount() - 1);
                }
            }
            case NO_SOIL -> lang.send(player, switch (crop.bed()) {
                case FARMLAND -> "crop.no_soil";
                case DIRT -> "crop.no_dirt";
                case WATER -> "crop.no_water";
                case LOG -> "crop.no_log";
                case SOUL -> "crop.no_soul";
            });
            case NO_ROOM -> lang.send(player, "crop.no_room");
            case FULL -> lang.send(player, "crop.full");
            case DENIED -> lang.send(player, "crop.denied");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Optional<CropService.Spot> spot = service.at(e.getBlock());
        if (Protection.testing()) {
            return; // una rotura de prueba solo pregunta por el terreno
        }
        if (spot.isEmpty()) {
            if (service.leftover(e.getBlock())) {
                e.setCancelled(true);
                if (!(e instanceof MachineBreakEvent) && service.allowed(e.getPlayer(), e.getBlock())) {
                    service.brush(e.getBlock());
                }
            }
            return;
        }
        e.setCancelled(true);
        if (e instanceof MachineBreakEvent) {
            return;
        }
        if (!service.allowed(e.getPlayer(), spot.get().block())) {
            lang.send(e.getPlayer(), "crop.denied");
        } else {
            service.breakAt(e.getPlayer(), e.getBlock(), e.getPlayer().getGameMode() != GameMode.CREATIVE);
        }
    }

    /** La hierba y las hojas dan a veces una semilla. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSeedBreak(BlockBreakEvent e) {
        Player player = e.getPlayer();
        if (Protection.testing() || e instanceof MachineBreakEvent || !e.isDropItems() || player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType() == Material.SHEARS || tool.getEnchantments().keySet().stream()
                .anyMatch(x -> x.getKey().getKey().equals("silk_touch"))) {
            return;
        }
        service.findSeed(e.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent e) {
        Material type = e.getBlock().getType(); // salta miles de veces por segundo: primero lo barato
        if (type == Material.TRIPWIRE || type == Material.STRUCTURE_VOID) {
            service.touched(e.getBlock());
        }
    }

    /** Un hilo pisado cambiaría de estado, y con él el dibujo. */
    @EventHandler(ignoreCancelled = true)
    public void onInside(EntityInsideBlockEvent e) {
        if (e.getBlock().getType() == Material.TRIPWIRE && CropLook.ours(e.getBlock().getBlockData())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (service.pop(e.getToBlock(), true) || service.brush(e.getToBlock())) {
            e.setCancelled(true); // el juego ya leyó el hilo y soltaría su cuerda; al quedar el hueco, el agua vuelve a entrar
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        service.pop(e.getBlock(), true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (e.getItem().getType().name().endsWith("_BUCKET") && e.getBlock().getBlockData() instanceof Directional d
                && service.at(e.getBlock().getRelative(d.getFacing())).isPresent()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (push(e, e.getBlocks())) {
            service.pop(e.getBlock().getRelative(e.getDirection()), true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        push(e, e.getBlocks());
    }

    private boolean push(BlockPistonEvent e, List<Block> blocks) {
        if (blocks.stream().anyMatch(b -> service.leftover(b) && service.locked(b))) {
            e.setCancelled(true);
            return false;
        }
        List.copyOf(blocks).forEach(b -> {
            if (!service.pop(b, true)) {
                service.brush(b);
            }
        });
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (!service.pop(e.getBlock(), true) && service.leftover(e.getBlock()) && service.locked(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /** Cualquier otra forma en que el juego lo rompa por su cuenta. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent e) {
        if (service.spared(e.getBlock())) {
            e.setCancelled(true);
        } else if (service.at(e.getBlock()).isPresent()) {
            e.setWillDrop(false);
            service.pop(e.getBlock(), true);
        } else if (service.leftover(e.getBlock())) {
            e.setWillDrop(false);
            e.setCancelled(service.locked(e.getBlock()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        explode(e.getExplosionResult(), e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        explode(e.getExplosionResult(), e.blockList());
    }

    private void explode(ExplosionResult result, List<Block> blocks) {
        if (result == ExplosionResult.DESTROY || result == ExplosionResult.DESTROY_WITH_DECAY) {
            blocks.removeIf(b -> service.pop(b, true) || service.brush(b));
        }
    }

    /** Seca se queda labrada mientras tenga algo plantado. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        if (e.getBlock().getType() == Material.FARMLAND && service.at(e.getBlock().getRelative(BlockFace.UP)).isPresent()) {
            e.setCancelled(true);
        }
    }

    /** Con la reserva de modelos, el bloque de una planta se podría tapar. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (e.getBlockReplacedState().getType() == Material.STRUCTURE_VOID && service.registered(e.getBlock()).isPresent()) {
            e.setCancelled(true); // aquí el bloque ya es el nuevo
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (!e.isNewChunk()) {
            service.load(e.getChunk());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent e) {
        service.unload(e.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent e) {
        service.unload(e.getWorld());
    }
}
