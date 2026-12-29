package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.event.DevicePlaceEvent;
import com.sack.rpgroll.utilities.chest.BukkitChestWorld;
import com.sack.rpgroll.utilities.multiblock.Body;
import com.sack.rpgroll.utilities.multiblock.FrameType;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.disk.DriveClicks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.gui.DriveMenu;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.ChestUpgrade;
import com.sack.rpgroll.utilities.store.ControllerType;
import com.sack.rpgroll.utilities.store.DrawerClicks;
import com.sack.rpgroll.utilities.store.DrawerClicks.Did;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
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
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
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
    private BiPredicate<Player, Block> canBreak = Protection::canBreak;
    private DrawerClicks drawers; // null: sin cajones
    private DriveClicks drives;
    private TerminalAccess rights;
    private ChestUpgrade upgrades; // null: no se cambian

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

    public void upgrades(ChestUpgrade upgrades) {
        this.upgrades = upgrades;
    }

    /** Quién abre una terminal, que lleva su propia lista. */
    public void terminals(TerminalAccess rights) {
        this.rights = rights;
    }

    public void drives(DriveClicks clicks) {
        this.drives = clicks;
    }

    public void drawers(DrawerClicks clicks) {
        this.drawers = clicks;
    }

    /** Para las pruebas: sin servidor no se puede preguntar a los plugins de protección. */
    void protection(BiPredicate<Player, Block> canBreak) {
        this.canBreak = canBreak;
    }

    /** En HIGH solo se decide: si algo lo cancela después, aún no ha nacido ningún dispositivo. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Optional<String> id = items.idOf(e.getItemInHand());
        if (id.isEmpty()) {
            return;
        }
        Optional<DeviceType> found = id.flatMap(registry::get);
        if (found.isEmpty()) {
            // Su bloque está desactivado, borrado o roto: sin cancelar, se colocaría como bloque del juego y el ítem se
            // perdería. Los materiales nuestros son PAPER o los para VanillaGuardListener antes.
            e.setCancelled(true);
            lang.send(e.getPlayer(), "rpgu.unknown_type", "type", id.get());
            return;
        }
        DeviceType type = found.get();
        Player p = e.getPlayer();
        BlockPos pos = BlockPos.of(e.getBlockPlaced());
        // shortcut: solo cuenta los dispositivos cargados; subir a un recuento en la base si hace falta.
        var ctx = context(p, pos, type, index.countByOwner(p.getUniqueId(), type.limitGroup()), index.countIn(pos.chunk(), type.limitGroup()));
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

    private static PlacementRules.PlaceContext context(Player p, BlockPos pos, DeviceType type, int owned, int inChunk) {
        String typePerm = "rpgutilities.device." + type.id();
        return new PlacementRules.PlaceContext(pos.world(), p.hasPermission("rpgutilities.machine.place"),
                // Sin el nodo declarado en plugin.yml, no tenerlo cuenta como permitido; solo un false explícito niega.
                !p.isPermissionSet(typePerm) || p.hasPermission(typePerm),
                type.tier() == 0 || p.hasPermission("rpgutilities.tier." + type.tier()),
                p.hasPermission("rpgutilities.bypass"), owned, inChunk, type.limitGroup());
    }

    /** En MONITOR ya nadie más puede cancelar: aquí nace el dispositivo. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaced(BlockPlaceEvent e) {
        items.idOf(e.getItemInHand()).flatMap(registry::get).ifPresent(type -> {
            UUID bound = items.boundId(e.getItemInHand()).orElse(null);
            if (type instanceof EndType && BukkitChestWorld.isChest(e.getBlockAgainst())) { // mira a su cofre
                service.place(e.getPlayer(), e.getBlockPlaced(), type, bound,
                        Front.toward(e.getBlockPlaced().getFace(e.getBlockAgainst())));
            } else {
                service.place(e.getPlayer(), e.getBlockPlaced(), type, bound);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (Protection.testing()) {
            // Una rotura de prueba (el clic izquierdo de aquí, o refuerzos y candados de otros módulos): se responde
            // la verdad, cancelando solo si este jugador no podría romperlo, y no se rompe nada.
            index.at(BlockPos.of(e.getBlock()))
                    .filter(d -> !allowed(e.getPlayer(), d, false, "rpgutilities.machine.break"))
                    .ifPresent(d -> e.setCancelled(true));
            return;
        }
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
        if (e.getAction() == Action.LEFT_CLICK_BLOCK && e.getHand() == EquipmentSlot.HAND) {
            leftClick(e);
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        BlockPos at = BlockPos.of(e.getClickedBlock());
        Optional<Device> d = index.whole(at); // de una pieza montada, su controlador
        // Con lag, el cliente cree que el primer clic puso el bloque delante del cajón y el segundo va contra él
        boolean ghost = d.isEmpty() && drawers != null && e.getClickedBlock().isEmpty();
        if (ghost) {
            d = drawers.recent(e.getPlayer()).flatMap(index::byId).filter(x -> x.pos.neighbour(Front.face(x)).equals(at));
        }
        if (d.isEmpty() || d.get().type instanceof FrameType) { // una carcasa suelta no tiene menú: se construye encima sin más
            return;
        }
        Player p = e.getPlayer();
        // Como con un cofre: agachado y con un bloque se coloca contra la pieza. Solo bloques: un hacha, un panal o
        // una brújula actuarían sobre el bloque portador.
        if (p.isSneaking() && e.isBlockInHand()) {
            upgrade(e, p, d.get());
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) {
            return; // el menú ya es cosa de la mano principal; un hacha en la otra le quitaría la cera al portador
        }
        if (!(rights != null && TerminalAccess.terminal(d.get()) ? rights.may(p, d.get(), TerminalAccess.Right.SEE) : allowed(p, d.get(), true, "rpgutilities.machine.use"))) {
            lang.send(p, "device.access-denied");
            return;
        }
        if (drawers != null && d.get().type instanceof DrawerType && (ghost || Front.toward(e.getBlockFace()) == Front.face(d.get()))
                && tell(p, drawers.right(p, d.get(), bin(p, d.get()))) != Did.MENU) {
            return;
        }
        if (drawers != null && d.get().type instanceof ControllerType t && !p.getInventory().getItemInMainHand().isEmpty()) {
            int n = drawers.stow(p, t.pieces(d.get()).stream().filter(x -> allowed(p, x, true, "rpgutilities.machine.use")).toList());
            if (n > 0) p.playSound(p, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 0.5f, 1);
            p.sendActionBar(n > 0 ? lang.component("device.drawer.stowed", "count", UtilitiesItems.number(n)) : lang.component("device.drawer.nothing_stowed"));
            return;
        }
        if (d.get().type instanceof MonitorType t && Front.toward(e.getBlockFace()) == Front.face(d.get()) && !p.getInventory().getItemInMainHand().isEmpty()) {
            if (t.pick(d.get(), p.getInventory().getItemInMainHand())) p.playSound(p, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 0.5f, 1);
            else lang.send(p, "menu.monitor.too_big");
            return;
        }
        if (drives != null && d.get().type instanceof DriveType && drives.disk(p.getInventory().getItemInMainHand())) {
            drives.put(p, d.get(), p.getInventory().getHeldItemSlot(), did -> DriveMenu.tell(lang, p, did));
            return;
        }
        if (menuOpener == null) {
            lang.send(p, "device.menu-unavailable");
        } else {
            menuOpener.accept(p, d.get());
        }
    }

    /** Agachado y con un cofre mejor en la mano: lo cambia en vez de ponerlo al lado. */
    private void upgrade(PlayerInteractEvent e, Player p, Device d) {
        ChestType to = upgrades == null || e.getHand() != EquipmentSlot.HAND ? null
                : upgrades.offered(d, p.getInventory().getItemInMainHand()).orElse(null);
        if (to == null) {
            return;
        }
        e.setCancelled(true);
        if (!allowed(p, d, false, "rpgutilities.machine.break")) {
            lang.send(p, "device.access-denied");
            return;
        }
        Optional<String> deny = rules.deny(context(p, d.pos, to, 0, 0)); // es el mismo sitio: los límites no cuentan
        if (deny.isPresent()) {
            lang.send(p, deny.get());
        } else if (canBreak.test(p, e.getClickedBlock())) { // si no, la protección ya avisó
            upgrades.run(p, d, to);
        }
    }

    /**
     * En supervivencia una barrera no se rompe: el golpe es la rotura, como con los muebles. En creativo la barrera
     * cae de un golpe y en aventura no se rompen bloques: ahí manda el juego, por {@link #onBreak}. La protección del
     * terreno se pregunta con una rotura de prueba, que es lo que en {@code onBreak} hace el evento real.
     */
    private void leftClick(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (front(e)) {
            return;
        }
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.ADVENTURE) {
            return;
        }
        Block b = e.getClickedBlock();
        Optional<Device> d = index.at(BlockPos.of(b)).filter(x -> x.type.carrier() == Material.BARRIER);
        if (d.isEmpty()) {
            return;
        }
        e.setCancelled(true);
        // De un golpe sin querer se desmontaría entera, o se iría con todos sus discos
        if ((Body.of(d.get().type) != null || d.get().type instanceof DriveType) && !p.isSneaking()) {
            lang.send(p, "device.sneak_to_break");
            return;
        }
        pick(p, d.get(), b);
    }

    /** Lo rompe si ese jugador puede, con el permiso de romper y la protección del terreno; si no, se lo dice. */
    public void pick(Player p, Device d) {
        pick(p, d, p.getWorld().getBlockAt(d.pos.x(), d.pos.y(), d.pos.z()));
    }

    private void pick(Player p, Device d, Block b) {
        if (!allowed(p, d, false, "rpgutilities.machine.break")) {
            lang.send(p, "device.access-denied");
        } else if (canBreak.test(p, b)) { // si no, la protección ya avisó
            service.breakDevice(d, p);
        }
    }

    /** Un golpe en el frente de un cajón saca y nunca rompe, tampoco en creativo: cancelado aquí, el juego no llega a romper. */
    private boolean front(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Optional<Device> d = drawers == null ? Optional.empty() : index.at(BlockPos.of(e.getClickedBlock()))
                .filter(x -> x.type instanceof DrawerType && Front.toward(e.getBlockFace()) == Front.face(x));
        if (d.isEmpty()) {
            return false;
        }
        e.setCancelled(true);
        if (allowed(p, d.get(), true, "rpgutilities.machine.use")) {
            tell(p, drawers.left(p, d.get(), bin(p, d.get())));
        } else {
            lang.send(p, "device.access-denied");
        }
        return true;
    }

    /** El compartimento al que mira; el evento no dice el punto en un golpe. */
    private static int bin(Player p, Device d) {
        if (((DrawerType) d.type).slots(d) == 1) {
            return 0;
        }
        RayTraceResult hit = p.rayTraceBlocks(6);
        return hit == null ? 0 : DrawerClicks.bin((DrawerType) d.type, Front.face(d),
                hit.getHitPosition().subtract(new Vector(d.pos.x(), d.pos.y(), d.pos.z())));
    }

    private Did tell(Player p, Did did) {
        switch (did) {
            case PUT, PUT_ALL -> p.playSound(p, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 0.5f, 1);
            case TOOK -> p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.3f, 1);
            case OTHER_ITEM, FULL, POCKETS_FULL, NO_STACK, NO_FORMS ->
                    p.sendActionBar(lang.component("device.drawer." + did.name().toLowerCase(Locale.ROOT)));
            case NOTHING, MENU -> { }
        }
        return did;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        if (e.isNewChunk()) { // un chunk recién generado no tiene dispositivos: sin consulta
            service.onNewChunk(e.getChunk());
        } else {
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
        return p.hasPermission("rpgutilities.bypass") || canAccess(p.getUniqueId(), d.owner, d.access, trust, use);
    }

    /**
     * El mismo modelo sin permisos ni bypass: si {@code who} puede con una pieza de {@code owner} con ese acceso. Lo
     * usa también la red de energía, entre los dueños de dos piezas vecinas.
     */
    public static boolean canAccess(UUID who, UUID owner, String access, TrustRepository trust, boolean use) {
        return who.equals(owner) || ("TRUSTED".equals(access) && trust.isTrusted(owner, who))
                || (use && "PUBLIC".equals(access));
    }
}
