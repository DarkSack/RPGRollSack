package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.event.DevicePlaceEvent;
import com.sack.rpgroll.utilities.energy.CableType;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DeviceListenerTest {
    @Test void cancelledDevicePlaceEventCancelsTheBlockPlace() {
        DeviceService service = mock(DeviceService.class);
        UtilitiesItems items = mock(UtilitiesItems.class);
        UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
        DeviceType type = mock(DeviceType.class);
        when(type.id()).thenReturn("furnace");
        when(type.limitGroup()).thenReturn(com.sack.rpgroll.utilities.api.LimitGroup.MACHINE);
        ItemStack stack = mock(ItemStack.class);
        when(items.idOf(stack)).thenReturn(Optional.of("furnace"));
        when(registry.get("furnace")).thenReturn(Optional.of(type));
        World w = mock(World.class);
        when(w.getName()).thenReturn("w");
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(w);
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.hasPermission(anyString())).thenReturn(true);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(stack);
        when(e.getPlayer()).thenReturn(p);
        when(e.getBlockPlaced()).thenReturn(block);
        var listener = new DeviceListener(service, new ChunkIndex(), items, registry,
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()), mock(TrustRepository.class), mock(LangManager.class), null,
                ev -> ((DevicePlaceEvent) ev).setCancelled(true));

        listener.onPlace(e);

        verify(e).setCancelled(true);
        verify(service, never()).place(any(), any(), any(), any());
    }

    // Revisión final de la 4B-1: con el bloque desactivado, borrado o roto, su ítem no se coloca como rejilla y se pierde.
    @Test void placingAnItemOfAnUnregisteredTypeIsCancelled() {
        DeviceService svc = mock(DeviceService.class);
        UtilitiesItems items = mock(UtilitiesItems.class);
        UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
        ItemStack stack = mock(ItemStack.class);
        when(items.idOf(stack)).thenReturn(Optional.of("compactor"));
        when(registry.get("compactor")).thenReturn(Optional.empty());
        Player p = mock(Player.class);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(stack);
        when(e.getPlayer()).thenReturn(p);
        LangManager lang = mock(LangManager.class);
        new DeviceListener(svc, new ChunkIndex(), items, registry, new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()),
                mock(TrustRepository.class), lang, null, ev -> { }).onPlace(e);
        verify(e).setCancelled(true);
        verify(lang).send(p, "rpgu.unknown_type", "type", "compactor");
        verify(svc, never()).place(any(), any(), any(), any());

        // Un ítem que no es nuestro sigue su camino.
        ItemStack vanilla = mock(ItemStack.class);
        when(items.idOf(vanilla)).thenReturn(Optional.empty());
        BlockPlaceEvent v = mock(BlockPlaceEvent.class);
        when(v.getItemInHand()).thenReturn(vanilla);
        new DeviceListener(svc, new ChunkIndex(), items, registry, new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()),
                mock(TrustRepository.class), lang, null, ev -> { }).onPlace(v);
        verify(v, never()).setCancelled(true);
    }

    // --- Fase 2, Tarea 5: romper con clic izquierdo un portador BARRIER ---

    private final DeviceService service = mock(DeviceService.class);
    private final ChunkIndex index = new ChunkIndex();
    private final World world = mock(World.class);

    private Device at(int x, Material carrier, UUID owner) {
        DeviceType type = mock(DeviceType.class);
        when(type.carrier()).thenReturn(carrier);
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 64, 0), owner, "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        index.put(d);
        return d;
    }

    private Block block(int x) {
        when(world.getName()).thenReturn("w");
        Block b = mock(Block.class);
        when(b.getWorld()).thenReturn(world);
        when(b.getX()).thenReturn(x);
        when(b.getY()).thenReturn(64);
        when(b.getZ()).thenReturn(0);
        return b;
    }

    private static PlayerInteractEvent leftClick(Player p, Block b) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.LEFT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getClickedBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(p);
        return e;
    }

    private static Player survival(UUID id, boolean canBreak) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(id);
        when(p.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(p.hasPermission("rpgutilities.machine.break")).thenReturn(canBreak);
        return p;
    }

    private DeviceListener listener(boolean protectionAllows) {
        var l = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()), mock(TrustRepository.class), mock(LangManager.class), null,
                ev -> { });
        l.protection((pl, b) -> protectionAllows);
        return l;
    }

    @Test void leftClickOnBarrierCarrierBreaksWithPermission() {
        UUID owner = UUID.randomUUID();
        Device cable = at(1, Material.BARRIER, owner);
        Device stone = at(2, Material.STONE, owner);
        Player p = survival(owner, true);
        PlayerInteractEvent onCable = leftClick(p, block(1));
        PlayerInteractEvent onStone = leftClick(p, block(2));

        listener(true).onInteract(onCable);
        listener(true).onInteract(onStone);

        verify(service).breakDevice(cable, p);
        verify(onCable).setCancelled(true);
        verify(service, never()).breakDevice(eq(stone), any()); // ese se rompe como bloque, por BlockBreakEvent
        verify(onStone, never()).setCancelled(true);
    }

    @Test void leftClickWithoutPermissionOrProtectionDoesNothing() {
        UUID owner = UUID.randomUUID();
        Device cable = at(1, Material.BARRIER, owner);
        PlayerInteractEvent noPerm = leftClick(survival(owner, false), block(1));
        PlayerInteractEvent stranger = leftClick(survival(UUID.randomUUID(), true), block(1));
        PlayerInteractEvent protectedArea = leftClick(survival(owner, true), block(1));
        Player creative = survival(owner, true);
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);
        PlayerInteractEvent inCreative = leftClick(creative, block(1));

        listener(true).onInteract(noPerm);
        listener(true).onInteract(stranger);
        listener(false).onInteract(protectedArea);
        listener(true).onInteract(inCreative); // en creativo la barrera se rompe sola: va por onBreak

        verify(service, never()).breakDevice(any(), any());
        verify(noPerm).setCancelled(true);
        verify(inCreative, never()).setCancelled(true);
        assertTrue(index.byId(cable.id).isPresent());
    }

    /** Fallo F1 del banco de la fase 2: agachado y con un bloque se coloca contra la pieza, como con un cofre. */
    @Test void sneakingWithABlockPlacesInsteadOfOpeningTheMenu() {
        UUID owner = UUID.randomUUID();
        at(1, Material.BARRIER, owner);
        Player sneaking = survival(owner, true);
        when(sneaking.isSneaking()).thenReturn(true);
        PlayerInteractEvent place = rightClick(sneaking, block(1), true);
        PlayerInteractEvent toolOrEmptyHand = rightClick(sneaking, block(1), false);
        PlayerInteractEvent standing = rightClick(survival(owner, true), block(1), true);

        listener(true).onInteract(place);
        listener(true).onInteract(toolOrEmptyHand);
        listener(true).onInteract(standing);

        verify(place, never()).setCancelled(true);
        verify(toolOrEmptyHand).setCancelled(true); // un hacha cambiaría el bloque portador
        verify(standing).setCancelled(true);
    }

    /** La mano secundaria no abre el menú, pero tampoco actúa: un hacha le quitaría la cera al portador. */
    @Test void offHandToolCannotChangeTheCarrier() {
        UUID owner = UUID.randomUUID();
        at(1, Material.WAXED_COPPER_GRATE, owner);
        Player sneaking = survival(owner, true);
        when(sneaking.isSneaking()).thenReturn(true);
        PlayerInteractEvent axe = rightClick(sneaking, block(1), false);
        PlayerInteractEvent blockSneaking = rightClick(sneaking, block(1), true);
        PlayerInteractEvent blockStanding = rightClick(survival(owner, true), block(1), true);
        LangManager lang = mock(LangManager.class);
        var listener = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()), mock(TrustRepository.class), lang, null, ev -> { });

        for (PlayerInteractEvent e : new PlayerInteractEvent[] {axe, blockSneaking, blockStanding}) {
            when(e.getHand()).thenReturn(EquipmentSlot.OFF_HAND);
            listener.onInteract(e);
        }

        verify(axe).setCancelled(true);
        verify(blockSneaking, never()).setCancelled(true);
        verify(blockStanding).setCancelled(true);
        verifyNoInteractions(lang); // ni menú ni un segundo aviso: eso lo hace la mano principal
    }

    private static PlayerInteractEvent rightClick(Player p, Block b, boolean blockInHand) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getClickedBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(p);
        when(e.isBlockInHand()).thenReturn(blockInHand);
        return e;
    }

    // --- Corrección de la Tarea 5: pruebas de protección de otros módulos y límites de cables ---

    /** Lo que hace Protection.canBreak mientras lanza su rotura de prueba (sin servidor no se puede llamar). */
    @SuppressWarnings("unchecked")
    private static void probing(boolean on) throws Exception {
        var f = com.sack.rpgroll.common.block.Protection.class.getDeclaredField("TESTING");
        f.setAccessible(true);
        ((ThreadLocal<Boolean>) f.get(null)).set(on);
    }

    private BlockBreakEvent probe(Player p, Block b) throws Exception {
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(p);
        probing(true);
        try {
            listener(true).onBreak(e);
        } finally {
            probing(false);
        }
        return e;
    }

    @Test void testBreakByStrangerIsDenied() throws Exception {
        at(1, Material.BARRIER, UUID.randomUUID());
        BlockBreakEvent e = probe(survival(UUID.randomUUID(), true), block(1));
        verify(e).setCancelled(true); // un refuerzo o un candado ajeno no puede tomar la máquina
        verify(service, never()).breakDevice(any(), any());
    }

    @Test void testBreakByOwnerIsAllowed() throws Exception {
        UUID owner = UUID.randomUUID();
        at(1, Material.BARRIER, owner);
        BlockBreakEvent e = probe(survival(owner, true), block(1));
        verify(e, never()).setCancelled(true); // así pasa la prueba de protección de su propio clic izquierdo
        verify(service, never()).breakDevice(any(), any());
    }

    private BlockPlaceEvent place(DeviceType type, Player p, int x) {
        UtilitiesItems items = mock(UtilitiesItems.class);
        UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
        ItemStack stack = mock(ItemStack.class);
        String id = type.id();
        when(items.idOf(stack)).thenReturn(Optional.of(id));
        when(registry.get(id)).thenReturn(Optional.of(type));
        Block b = block(x);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(stack);
        when(e.getPlayer()).thenReturn(p);
        when(e.getBlockPlaced()).thenReturn(b);
        new DeviceListener(service, index, items, registry, new PlacementRules(new PlacementRules.Limit(50, 1), new PlacementRules.Limit(50, 2), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()),
                mock(TrustRepository.class), mock(LangManager.class), null, ev -> { }).onPlace(e);
        return e;
    }

    private Device put(DeviceType type, int x, UUID owner) {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 64, 0), owner, "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        index.put(d);
        return d;
    }

    @Test void cablesHaveTheirOwnPlacementLimits() {
        UUID owner = UUID.randomUUID();
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(owner);
        when(p.hasPermission(anyString())).thenReturn(true);
        when(p.hasPermission("rpgutilities.bypass")).thenReturn(false);
        DeviceType furnace = mock(DeviceType.class);
        when(furnace.id()).thenReturn("furnace");
        when(furnace.limitGroup()).thenReturn(com.sack.rpgroll.utilities.api.LimitGroup.MACHINE);
        DeviceType cable = TestBlocks.cable(1);
        put(cable, 1, owner);

        verify(place(furnace, p, 5), never()).setCancelled(true); // el cable no gasta el límite de dispositivos
        put(furnace, 2, owner);
        verify(place(furnace, p, 6)).setCancelled(true);          // límite de dispositivos por chunk: 1

        verify(place(cable, p, 7), never()).setCancelled(true);
        put(cable, 3, owner);
        verify(place(cable, p, 8)).setCancelled(true);            // límite de cables por chunk: 2
    }

    /** Un extremo de tubería puesto contra un cofre lo mira; contra otra cosa, o si no es un extremo, decide el jugador. */
    @Test void anEndFacesTheChestItIsPlacedAgainst() {
        DeviceType end = new com.sack.rpgroll.utilities.pipe.EndType(TestBlocks.def("extractor", "{type: extractor, tier: 1, rate: 16}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("extractor"), (d, t) -> { }, s -> false);
        Player p = mock(Player.class);
        Block chest = block(4);
        org.bukkit.block.Barrel barrel = mock(org.bukkit.block.Barrel.class);
        when(chest.getState(false)).thenReturn(barrel);
        Block stone = block(4);
        when(stone.getState(false)).thenReturn(mock(org.bukkit.block.BlockState.class));
        Block drawer = block(4); // de otro plugin
        when(drawer.getState(false)).thenReturn(mock(org.bukkit.block.BlockState.class));
        com.sack.rpgroll.common.block.ItemContainers drawers = b -> b == drawer
                ? Optional.of(mock(com.sack.rpgroll.common.block.ItemContainer.class)) : Optional.empty();
        var services = mock(org.bukkit.plugin.ServicesManager.class);
        when(services.getRegistrations(com.sack.rpgroll.common.block.ItemContainers.class)).thenReturn(java.util.List.of(
                new org.bukkit.plugin.RegisteredServiceProvider<>(com.sack.rpgroll.common.block.ItemContainers.class, drawers,
                        org.bukkit.plugin.ServicePriority.Normal, mock(org.bukkit.plugin.Plugin.class))));
        for (DeviceType type : java.util.List.of(end, TestBlocks.cable(1))) {
            for (Block against : java.util.List.of(chest, drawer, stone)) {
                DeviceService service = mock(DeviceService.class);
                UtilitiesItems items = mock(UtilitiesItems.class);
                UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
                ItemStack stack = mock(ItemStack.class);
                when(items.idOf(stack)).thenReturn(Optional.of("x"));
                when(items.boundId(stack)).thenReturn(Optional.empty());
                when(registry.get("x")).thenReturn(Optional.of(type));
                Block placed = block(5);
                when(placed.getFace(against)).thenReturn(org.bukkit.block.BlockFace.WEST);
                BlockPlaceEvent e = mock(BlockPlaceEvent.class);
                when(e.getItemInHand()).thenReturn(stack);
                when(e.getPlayer()).thenReturn(p);
                when(e.getBlockPlaced()).thenReturn(placed);
                when(e.getBlockAgainst()).thenReturn(against);
                try (var bukkit = mockStatic(org.bukkit.Bukkit.class)) {
                    bukkit.when(org.bukkit.Bukkit::getServicesManager).thenReturn(services);
                    new DeviceListener(service, index, items, registry, mock(PlacementRules.class), mock(TrustRepository.class),
                            mock(LangManager.class), null, ev -> { }).onPlaced(e);
                }
                boolean faces = type == end && against != stone;
                verify(service, times(faces ? 1 : 0)).place(p, placed, type, null, 3);
                verify(service, times(faces ? 0 : 1)).place(p, placed, type, null);
            }
        }
    }

    // ---- máquinas de varios bloques (4E) ----

    @Test void clickingAPieceOpensItsController() {
        UUID owner = UUID.randomUUID();
        Device piece = at(1, Material.BARRIER, UUID.randomUUID()); // de alguien de confianza
        Device loose = at(3, Material.BARRIER, owner);
        Device big = at(2, Material.BARRIER, owner);
        index.claim(big, Set.of(piece.pos), java.util.Collections.nCopies(6, java.util.List.of()));
        Player p = survival(owner, true);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        java.util.List<Device> opened = new java.util.ArrayList<>();
        var l = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()), mock(TrustRepository.class), mock(LangManager.class),
                (who, d) -> opened.add(d), ev -> { });
        for (int x : new int[] {1, 3, 2}) l.onInteract(rightClick(p, block(x), false));
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(big, loose, big), opened);
        l.protection((pl, b) -> true);
        when(p.hasPermission("rpgutilities.bypass")).thenReturn(true);
        l.onInteract(leftClick(p, block(1)));
        verify(service).breakDevice(piece, p); // se rompe la pieza tocada
    }

    /** Se construye con decenas de ellas: una suelta es como un bloque cualquiera, sin menú y sin tener que agacharse. */
    @Test void aLooseFrameIsBuiltUponWithoutSneaking() {
        UUID owner = UUID.randomUUID();
        var frame = new com.sack.rpgroll.utilities.multiblock.FrameType(com.sack.rpgroll.utilities.block.BlockFile.parse("frame",
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.StringReader("type: frame\ntier: 3\n")), t -> 0L).def(), () -> null);
        Device piece = new Device(UUID.randomUUID(), frame, new BlockPos("w", 1, 64, 0), owner, "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, null));
        index.put(piece);
        Player p = survival(owner, true);
        PlayerInteractEvent e = rightClick(p, block(1), true);
        listener(true).onInteract(e);
        verify(e, never()).setCancelled(true);
        Device big = at(2, Material.BARRIER, owner);
        index.claim(big, Set.of(piece.pos), java.util.Collections.nCopies(6, java.util.List.of()));
        listener(true).onInteract(e);
        verify(e).setCancelled(true); // montada ya es su máquina
    }

    /** Una barrera cae de un golpe: el controlador, solo agachándose. */
    @Test void theControllerNeedsSneakingToBreak() {
        UUID owner = UUID.randomUUID();
        var type = new com.sack.rpgroll.utilities.machine.MachineType(new com.sack.rpgroll.utilities.api.MachineSpec("big", 3, 1, false),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> null, () -> null, d -> { },
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("big"), () -> null, () -> null, false,
                new com.sack.rpgroll.utilities.multiblock.Body(com.sack.rpgroll.utilities.multiblock.Pattern.parse(
                        java.util.List.of(java.util.List.of("C#")), java.util.Map.of('#', "frame")), 1, true));
        Device big = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 64, 0), owner, "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, null));
        index.put(big);
        LangManager lang = mock(LangManager.class);
        var l = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()), mock(TrustRepository.class), lang, null, ev -> { });
        l.protection((pl, b) -> true);
        Player p = survival(owner, true);
        PlayerInteractEvent standing = leftClick(p, block(1));
        l.onInteract(standing);
        verify(standing).setCancelled(true);
        verify(service, never()).breakDevice(any(), any());
        verify(lang).send(p, "device.sneak_to_break");
        when(p.isSneaking()).thenReturn(true);
        l.onInteract(leftClick(p, block(1)));
        verify(service).breakDevice(big, p);
    }

    // --- Fase 6A: el frente de un cajón ---

    private Device drawer(UUID owner) {
        var def = com.sack.rpgroll.utilities.block.TestBlocks.def("cajon", "{type: drawer, tier: 1, bins: 1, capacity: 2048}");
        FakeStacks stacks = new FakeStacks();
        var type = new com.sack.rpgroll.utilities.store.DrawerType(def, () -> null, stacks, null, d -> { });
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 64, 0), owner, "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, stacks));
        d.data("front", "1"); // al sur
        index.put(d);
        return d;
    }

    private static PlayerInteractEvent on(PlayerInteractEvent e, org.bukkit.block.BlockFace face) {
        when(e.getBlockFace()).thenReturn(face);
        return e;
    }

    private final com.sack.rpgroll.utilities.store.DrawerClicks clicks = mock(com.sack.rpgroll.utilities.store.DrawerClicks.class, i ->
            i.getMethod().getReturnType().isEnum() ? com.sack.rpgroll.utilities.store.DrawerClicks.Did.NOTHING : null);

    @Test void hittingTheFrontOfADrawerTakesAndNeverBreaks() {
        UUID owner = UUID.randomUUID();
        Device d = drawer(owner);
        for (GameMode mode : new GameMode[]{GameMode.SURVIVAL, GameMode.CREATIVE}) {
            Player p = survival(owner, true);
            when(p.getGameMode()).thenReturn(mode);
            when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
            PlayerInteractEvent e = on(leftClick(p, block(1)), org.bukkit.block.BlockFace.SOUTH);
            DeviceListener l = listener(true);
            l.drawers(clicks);
            l.onInteract(e);
            verify(e).setCancelled(true);
            verify(clicks).left(p, d, 0);
        }
        verify(service, never()).breakDevice(any(), any());
    }

    @Test void hittingAnotherSideBreaksItWithPermission() {
        UUID owner = UUID.randomUUID();
        Device d = drawer(owner);
        DeviceListener l = listener(true);
        l.drawers(clicks);
        l.onInteract(on(leftClick(survival(owner, false), block(1)), org.bukkit.block.BlockFace.NORTH));
        verify(service, never()).breakDevice(any(), any());
        Player p = survival(owner, true);
        l.onInteract(on(leftClick(p, block(1)), org.bukkit.block.BlockFace.NORTH));
        verify(service).breakDevice(d, p);
        verify(clicks, never()).left(any(), any(), anyInt());
    }

    @Test void aStrangerNeitherPutsNorTakes() {
        drawer(UUID.randomUUID());
        Player p = survival(UUID.randomUUID(), true);
        when(p.hasPermission(anyString())).thenAnswer(i -> !i.getArgument(0).equals("rpgutilities.bypass"));
        DeviceListener l = listener(true);
        l.drawers(clicks);
        PlayerInteractEvent left = on(leftClick(p, block(1)), org.bukkit.block.BlockFace.SOUTH);
        PlayerInteractEvent right = on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.SOUTH);
        l.onInteract(left);
        l.onInteract(right);
        verify(left).setCancelled(true);
        verify(right).setCancelled(true);
        verifyNoInteractions(clicks);
    }

    @Test void rightClickOnTheFrontStoresAndElsewhereOpensTheMenu() {
        UUID owner = UUID.randomUUID();
        Device d = drawer(owner);
        Player p = survival(owner, true);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        java.util.List<Device> opened = new java.util.ArrayList<>();
        var l = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()),
                mock(TrustRepository.class), mock(LangManager.class), (who, x) -> opened.add(x), ev -> { });
        l.drawers(clicks);
        l.onInteract(on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.SOUTH));
        verify(clicks).right(p, d, 0);
        assertTrue(opened.isEmpty());
        l.onInteract(on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.UP));
        assertTrue(opened.equals(java.util.List.of(d)));
        when(clicks.right(p, d, 0)).thenReturn(com.sack.rpgroll.utilities.store.DrawerClicks.Did.MENU);
        l.onInteract(on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.SOUTH));
        assertTrue(opened.equals(java.util.List.of(d, d)));
    }

    /** Con lag, el cliente cree que puso el bloque delante del cajón y el segundo clic va contra él: aquí solo hay aire. */
    @Test void theSecondClickOnTheGhostBlockInFrontIsForTheDrawer() {
        UUID owner = UUID.randomUUID();
        Device d = drawer(owner);
        Player p = survival(owner, true);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        DeviceListener l = listener(true);
        l.drawers(clicks);
        Block front = block(1);
        when(front.getZ()).thenReturn(1);
        when(front.isEmpty()).thenReturn(true);
        when(clicks.recent(p)).thenReturn(java.util.Optional.empty());
        PlayerInteractEvent stray = on(rightClick(p, front, false), org.bukkit.block.BlockFace.UP);
        l.onInteract(stray);
        verify(stray, never()).setCancelled(true);
        verify(clicks, never()).right(any(), any(), anyInt());
        when(clicks.recent(p)).thenReturn(java.util.Optional.of(d.id));
        PlayerInteractEvent e = on(rightClick(p, front, false), org.bukkit.block.BlockFace.UP);
        l.onInteract(e);
        verify(e).setCancelled(true);
        verify(clicks).right(p, d, 0);
        when(front.getZ()).thenReturn(-1); // detrás, no
        PlayerInteractEvent behind = on(rightClick(p, front, false), org.bukkit.block.BlockFace.UP);
        l.onInteract(behind);
        verify(behind, never()).setCancelled(true);
    }

    @Test void theFrontOfADrawerIsAlwaysASide() {
        Device d = drawer(UUID.randomUUID());
        org.junit.jupiter.api.Assertions.assertTrue(com.sack.rpgroll.utilities.world.Front.has(d.type));
        // Mirando al norte y al suelo: el frente da al sur, a quien lo pone
        org.junit.jupiter.api.Assertions.assertEquals(1, com.sack.rpgroll.utilities.world.Front.looking(d.type, 180, 90));
    }

    // --- Cambiar un cofre puesto por uno mejor ---

    private final com.sack.rpgroll.utilities.store.ChestUpgrade upgrades = mock(com.sack.rpgroll.utilities.store.ChestUpgrade.class);

    private boolean upgraded(boolean sneaking, boolean protection, String... denied) {
        UUID owner = UUID.randomUUID();
        Device d = at(1, Material.BARRIER, owner);
        var to = mock(com.sack.rpgroll.utilities.store.ChestType.class);
        when(to.id()).thenReturn("chest_gold");
        when(to.tier()).thenReturn(2);
        when(to.limitGroup()).thenReturn(com.sack.rpgroll.utilities.api.LimitGroup.STORAGE);
        reset(upgrades);
        when(upgrades.offered(any(), any())).thenReturn(Optional.of(to));
        Player p = survival(owner, true);
        when(p.hasPermission(anyString())).thenAnswer(i -> !java.util.List.of(denied).contains(i.<String>getArgument(0)) && !i.getArgument(0).equals("rpgutilities.bypass"));
        when(p.isSneaking()).thenReturn(sneaking);
        when(p.getInventory()).thenReturn(mock(org.bukkit.inventory.PlayerInventory.class));
        PlayerInteractEvent e = on(rightClick(p, block(1), true), org.bukkit.block.BlockFace.UP);
        DeviceListener l = listener(protection);
        l.upgrades(upgrades);
        l.onInteract(e);
        verify(e).setCancelled(true);
        boolean ran = !org.mockito.Mockito.mockingDetails(upgrades).getInvocations().stream().filter(i -> i.getMethod().getName().equals("run")).toList().isEmpty();
        if (ran) verify(upgrades).run(p, d, to);
        index.remove(d.id);
        return ran;
    }

    @Test void sneakingWithABetterChestChangesIt() {
        assertTrue(upgraded(true, true));
        assertTrue(!upgraded(false, true), "de pie abre el menú");
    }

    @Test void changingAChestNeedsWhatBreakingAndPlacingDo() {
        assertTrue(!upgraded(true, false));
        for (String no : new String[]{"rpgutilities.machine.break", "rpgutilities.machine.place", "rpgutilities.tier.2"}) assertTrue(!upgraded(true, true, no), no);
    }

    // --- Fase 6B: la unidad de discos ---

    private final com.sack.rpgroll.utilities.disk.DiskFixture disks = new com.sack.rpgroll.utilities.disk.DiskFixture(new FakeStacks(), d -> { });
    private final com.sack.rpgroll.utilities.disk.DriveClicks driveClicks = mock(com.sack.rpgroll.utilities.disk.DriveClicks.class);

    @Test void aDiskInHandGoesInAndAnythingElseOpensTheMenu() {
        UUID owner = UUID.randomUUID();
        Device d = disks.drive(new BlockPos("w", 1, 64, 0), owner);
        index.put(d);
        java.util.List<Device> opened = new java.util.ArrayList<>();
        var l = new DeviceListener(service, index, mock(UtilitiesItems.class), mock(UtilitiesRegistry.class),
                new PlacementRules(new PlacementRules.Limit(50, 16), new PlacementRules.Limit(2000, 256), new PlacementRules.Limit(300, 64), new PlacementRules.Limit(500, 128), Set.of()),
                mock(TrustRepository.class), mock(LangManager.class), (who, x) -> opened.add(x), ev -> { });
        l.drives(driveClicks);
        Player p = survival(owner, true);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        org.bukkit.inventory.PlayerInventory inv = mock(org.bukkit.inventory.PlayerInventory.class);
        when(p.getInventory()).thenReturn(inv);
        when(inv.getHeldItemSlot()).thenReturn(4);
        ItemStack disk = mock(ItemStack.class);
        when(inv.getItemInMainHand()).thenReturn(disk);
        when(driveClicks.disk(disk)).thenReturn(true);
        l.onInteract(on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.UP));
        verify(driveClicks).put(eq(p), eq(d), eq(4), any());
        assertTrue(opened.isEmpty());
        when(driveClicks.disk(disk)).thenReturn(false);
        l.onInteract(on(rightClick(p, block(1), false), org.bukkit.block.BlockFace.UP));
        assertTrue(opened.equals(java.util.List.of(d)));
        Player stranger = survival(UUID.randomUUID(), false);
        when(stranger.getInventory()).thenReturn(inv);
        when(driveClicks.disk(disk)).thenReturn(true);
        l.onInteract(on(rightClick(stranger, block(1), false), org.bukkit.block.BlockFace.UP));
        verify(driveClicks, times(1)).put(any(), any(), anyInt(), any());
    }

    @Test void aDriveOnlyBreaksWhileSneaking() {
        UUID owner = UUID.randomUUID();
        Device d = disks.drive(new BlockPos("w", 1, 64, 0), owner);
        index.put(d);
        DeviceListener l = listener(true);
        Player p = survival(owner, true);
        l.onInteract(leftClick(p, block(1)));
        verify(service, never()).breakDevice(any(), any());
        when(p.isSneaking()).thenReturn(true);
        l.onInteract(leftClick(p, block(1)));
        verify(service).breakDevice(d, p);
    }
}
