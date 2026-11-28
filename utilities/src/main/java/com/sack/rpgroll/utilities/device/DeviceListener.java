package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.event.DevicePlaceEvent;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Colocar, romper y usar dispositivos desde los eventos del juego. */
public final class DeviceListener implements Listener {
    private final DeviceService service;
    private final ChunkIndex index;
    private final UtilitiesItems items;
    private final UtilitiesRegistry registry;
    private volatile PlacementRules rules; // /rpgu reload la cambia
    private final TrustRepository trust;
    private final LangManager lang;
    private final BiConsumer<Player, Device> menuOpener;
    private final Consumer<Event> events;

    public DeviceListener(DeviceService service, ChunkIndex index, UtilitiesItems items, UtilitiesRegistry registry,
            PlacementRules rules, TrustRepository trust, LangManager lang, BiConsumer<Player, Device> menuOpenerOrNull,
            Consumer<Event> events) {
        this.service = service;
        this.index = index;
        this.items = items;
        this.registry = registry;
        this.rules = rules;
        this.trust = trust;
        this.lang = lang;
        this.menuOpener = menuOpenerOrNull;
        this.events = events;
    }

    public void rules(PlacementRules rules) {
        this.rules = rules;
    }

    /** En HIGH solo se decide: si algo lo cancela después, aún no ha nacido ningún dispositivo. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Optional<DeviceType> found = items.idOf(e.getItemInHand()).flatMap(registry::get);
        if (found.isEmpty()) {
            return;
        }
        DeviceType type = found.get();
        Player p = e.getPlayer();
        BlockPos pos = BlockPos.of(e.getBlockPlaced());
        String typePerm = "rpgutilities.device." + type.id();
        var ctx = new PlacementRules.PlaceContext(pos.world(), p.hasPermission("rpgutilities.machine.place"),
                // Sin el nodo declarado en plugin.yml, no tenerlo cuenta como permitido; solo un false explícito niega.
                !p.isPermissionSet(typePerm) || p.hasPermission(typePerm),
                type.tier() == 0 || p.hasPermission("rpgutilities.tier." + type.tier()),
                p.hasPermission("rpgutilities.bypass"),
                // shortcut: solo cuenta los dispositivos cargados; subir a un recuento en la base si hace falta.
                index.countByOwner(p.getUniqueId()), index.countIn(pos.chunk()));
        Optional<String> deny = rules.deny(ctx);
        if (deny.isPresent()) {
            e.setCancelled(true);
            lang.send(p, deny.get());
            return;
        }
        var ev = new DevicePlaceEvent(p, type, e.getBlockPlaced());
        events.accept(ev);
        if (ev.isCancelled()) {
            e.setCancelled(true);
        }
    }

    /** En MONITOR ya nadie más puede cancelar: aquí nace el dispositivo. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaced(BlockPlaceEvent e) {
        items.idOf(e.getItemInHand()).flatMap(registry::get).ifPresent(type ->
                service.place(e.getPlayer(), e.getBlockPlaced(), type, items.boundId(e.getItemInHand()).orElse(null)));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Optional<Device> d = index.at(BlockPos.of(e.getBlock()));
        if (d.isEmpty()) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!allowed(p, d.get(), false, "rpgutilities.machine.break")) {
            lang.send(p, "device.access-denied");
            return;
        }
        service.breakDevice(d.get(), p);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Optional<Device> d = index.at(BlockPos.of(e.getClickedBlock()));
        if (d.isEmpty()) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!allowed(p, d.get(), true, "rpgutilities.machine.use")) {
            lang.send(p, "device.access-denied");
            return;
        }
        if (menuOpener == null) {
            lang.send(p, "device.menu-unavailable");
        } else {
            menuOpener.accept(p, d.get());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (!e.isNewChunk()) { // un chunk recién generado no tiene dispositivos: sin consulta
            service.onChunkLoad(e.getChunk());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent e) {
        service.onChunkUnload(e.getChunk());
    }

    /** Dueño, confiado si el acceso es TRUSTED, público (solo para usar) o bypass; además del permiso de la acción. */
    private boolean allowed(Player p, Device d, boolean use, String perm) {
        return allowed(p, d, trust, use, perm);
    }

    /** Mismo criterio para el listener y para los menús abiertos (que lo repiten en cada clic). */
    public static boolean allowed(Player p, Device d, TrustRepository trust, boolean use, String perm) {
        if (!p.hasPermission(perm)) {
            return false;
        }
        return p.hasPermission("rpgutilities.bypass") || p.getUniqueId().equals(d.owner)
                || ("TRUSTED".equals(d.access) && trust.isTrusted(d.owner, p.getUniqueId()))
                || (use && "PUBLIC".equals(d.access));
    }
}
