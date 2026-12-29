package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Feasts;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Poner, abrir y romper estaciones, y que nada las mueva por su cuenta. */
public final class StationListener implements Listener {

    /** Si ese jugador puede poner ese ítem ahí. */
    public interface PlaceCheck {
        boolean allows(Player player, Block block, ItemStack item);
    }

    private final StationService service;
    private final LangManager lang;
    private final BiConsumer<Player, Station> open;
    private final PlaceCheck canPlace;
    private final Predicate<Block> opens;
    private final Predicate<Block> planted;

    /**
     * @param opens   si un clic en ese bloque hace algo por sí solo, como abrir un cofre
     * @param planted si ahí hay un cultivo: no se le pone una estación encima
     */
    public StationListener(StationService service, LangManager lang, BiConsumer<Player, Station> open, PlaceCheck canPlace,
            Predicate<Block> opens, Predicate<Block> planted) {
        this.service = service;
        this.lang = lang;
        this.open = open;
        this.canPlace = canPlace;
        this.opens = opens;
        this.planted = planted;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Optional<Station> clicked = service.at(e.getClickedBlock());
        Optional<StationKind> held = CookingItems.id(e.getItem()).flatMap(StationKind::byId);
        if (held.isPresent() && (planted.test(target(e)) || !e.getPlayer().isSneaking() && planted.test(e.getClickedBlock()))) {
            return; // ese clic es para la planta
        }
        // Agachado se coloca contra lo que sea; de pie, un cofre o una estación se abren antes.
        if (held.isPresent() && (e.getPlayer().isSneaking() || (clicked.isEmpty() || passive(clicked.get())) && !opens.test(e.getClickedBlock()))) {
            place(e, held.get());
        } else {
            clicked.ifPresent(station -> use(e, station));
        }
    }

    private void use(PlayerInteractEvent e, Station station) {
        Player player = e.getPlayer();
        if (player.isSneaking() && e.isBlockInHand()) {
            return; // como con un cofre: agachado se coloca contra ella
        }
        if (!station.locked() && station.state().kind().surface() && e.getBlockFace() == BlockFace.UP && CookingItems.id(e.getItem()).isPresent()
                && (player.isSneaking() || Feasts.of(e.getItem()).isPresent())) {
            return; // se sirve encima
        }
        if (passive(station) && !spoils(e.getItem())) {
            return;
        }
        e.setCancelled(true); // también con la otra mano: un hacha le quitaría la cera a la rejilla
        if (e.getHand() != EquipmentSlot.HAND || passive(station)) {
            return;
        }
        if (station.locked()) {
            lang.send(player, "station.locked");
        } else if (station.state().kind() == StationKind.TABLE && service.reaches(player, station)) {
            open.accept(player, station); // a la mesa se sienta cualquiera
        } else if (!service.allowed(player, station)) {
            lang.send(player, refusal(player, station));
        } else if (service.isLiquid(e.getItem())
                && service.insert(player, station, player.getInventory().getHeldItemSlot())) {
            return;
        } else if (station.state().kind() == StationKind.SINK) {
            lang.send(player, "station.sink");
        } else {
            open.accept(player, station);
        }
    }

    private static boolean passive(Station station) {
        return !station.locked() && station.state().kind().passive();
    }

    /** Un hacha le quita la cera a la rejilla, y un cubo la anega. */
    private static boolean spoils(ItemStack item) {
        return item != null && (item.getType().name().endsWith("_AXE") || item.getType().name().endsWith("BUCKET"));
    }

    private String refusal(Player player, Station station) {
        return service.opens(player, station) ? "station.denied" : "pantry.private";
    }

    private static Block target(PlayerInteractEvent e) {
        return e.getClickedBlock().isReplaceable() ? e.getClickedBlock() : e.getClickedBlock().getRelative(e.getBlockFace());
    }

    private void place(PlayerInteractEvent e, StationKind kind) {
        Player player = e.getPlayer();
        e.setCancelled(true);
        Block target = target(e);
        if (player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SPECTATOR
                || !target.isReplaceable() || !target.getWorld().getNearbyEntities(target.getBoundingBox(),
                        x -> x instanceof LivingEntity).isEmpty()) {
            return;
        }
        if (!player.hasPermission("rpgcooking.use") || !canPlace.allows(player, target, e.getItem())) {
            lang.send(player, "station.denied");
            return;
        }
        service.place(player, target, kind);
        if (player.getGameMode() != GameMode.CREATIVE) {
            e.getItem().setAmount(e.getItem().getAmount() - 1);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Optional<Station> station = service.at(e.getBlock());
        if (Protection.testing() || station.isEmpty()) {
            return; // una rotura de prueba solo pregunta por el terreno
        }
        e.setCancelled(true);
        if (e instanceof MachineBreakEvent) {
            return;
        }
        if (station.get().locked()) {
            lang.send(e.getPlayer(), "station.locked");
        } else if (!service.allowed(e.getPlayer(), station.get())) {
            lang.send(e.getPlayer(), refusal(e.getPlayer(), station.get()));
        } else {
            service.breakAt(station.get(), e.getPlayer().getGameMode() != GameMode.CREATIVE);
        }
    }

    // Al final, para que quien protege el terreno pueda cancelarla o quitar bloques de la lista.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        explode(e.getExplosionResult(), e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        explode(e.getExplosionResult(), e.blockList());
    }

    private void explode(ExplosionResult result, List<Block> blocks) {
        if (result != ExplosionResult.DESTROY && result != ExplosionResult.DESTROY_WITH_DECAY) {
            return; // una carga de viento avisa de los bloques que toca, pero no rompe ninguno
        }
        List<Station> hit = new ArrayList<>();
        blocks.removeIf(b -> service.at(b).map(hit::add).orElse(false)); // para que el juego no quite el bloque por su cuenta
        hit.forEach(station -> service.breakAt(station, true));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        cancelIfAny(e.getBlocks(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        cancelIfAny(e.getBlocks(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        cancelIfAny(List.of(e.getBlock()), e);
    }

    /** Un cubo de agua desde un dispensador anegaría la rejilla. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (e.getItem().getType().name().endsWith("_BUCKET") && e.getBlock().getBlockData() instanceof Directional d) {
            BlockFace face = d.getFacing();
            cancelIfAny(List.of(e.getBlock().getRelative(face)), e);
        }
    }

    private void cancelIfAny(List<Block> blocks, Cancellable e) {
        if (blocks.stream().anyMatch(b -> service.at(b).isPresent())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (!e.isNewChunk()) {
            service.load(e.getChunk());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        service.entitiesLoaded(e.getChunk(), e.getEntities());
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
