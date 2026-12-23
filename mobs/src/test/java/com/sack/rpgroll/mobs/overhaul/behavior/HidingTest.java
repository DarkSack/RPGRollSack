package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.overhaul.action.TempBlocks;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La emboscada: quieta y callada hasta que alguien se acerca, la golpea o la toca. */
class HidingTest {

    private static final String AMBUSH = """
            on-blocks: [MOSS_BLOCK]
            needs-model: true
            still: true
            silent: true
            burns-in-day: false
            invisible-seconds: 0
            animation: hide
            reveal: {distance: 4.0, sneaking-distance: 2.5, animation: reveal, animation-seconds: 0.6}
            return-after: 10
            """;

    private final UUID id = UUID.randomUUID();
    private final World world = mock(World.class);
    private final Zombie zombie = mock(Zombie.class);
    private final Block feet = mock(Block.class);
    private final Block below = mock(Block.class);
    private final Player player = mock(Player.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final Set<UUID> modeled = new HashSet<>(Set.of(id));
    private final List<String> triggered = new ArrayList<>();

    private HideSettings settings = settings(AMBUSH);
    private long now = 1_000_000;
    private final Hiding hiding = new Hiding(runtime, v -> settings, () -> now);
    private MockedStatic<Bukkit> bukkit;

    private static HideSettings settings(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return HideSettings.from(config, HideSettings.LEGACY, "prueba");
    }

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(zombie);
        when(runtime.variantOf(zombie)).thenReturn(Optional.of(variant));
        when(runtime.modeled()).thenReturn(modeled);

        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        Map<Object, Object> data = new HashMap<>();
        when(pdc.has(any())).thenAnswer(i -> data.containsKey(i.getArgument(0)));
        when(pdc.get(any(), any())).thenAnswer(i -> data.get(i.getArgument(0)));
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(), any());
        doAnswer(i -> data.remove(i.<Object>getArgument(0))).when(pdc).remove(any());

        when(zombie.getUniqueId()).thenReturn(id);
        when(zombie.getPersistentDataContainer()).thenReturn(pdc);
        when(zombie.getWorld()).thenReturn(world);
        when(zombie.getPassengers()).thenReturn(List.of());
        when(zombie.isOnGround()).thenReturn(true);
        when(zombie.getVelocity()).thenReturn(new Vector());
        boolean[] state = {true, false};
        when(zombie.isAware()).thenAnswer(i -> state[0]);
        when(zombie.isSilent()).thenAnswer(i -> state[1]);
        doAnswer(i -> state[0] = i.getArgument(0)).when(zombie).setAware(anyBoolean());
        doAnswer(i -> state[1] = i.getArgument(0)).when(zombie).setSilent(anyBoolean());

        when(zombie.getLocation()).thenAnswer(i -> new Location(world, 0.5, 64, 0.5));
        when(world.getBlockAt(any(Location.class))).thenReturn(feet);
        when(feet.getType()).thenReturn(Material.AIR);
        when(feet.getRelative(anyInt(), anyInt(), anyInt())).thenReturn(below);
        when(below.getType()).thenReturn(Material.MOSS_BLOCK);

        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(zombie.hasLineOfSight(player)).thenReturn(true);
        when(world.getPlayers()).thenReturn(List.of(player));
        playerAt(20);

        hiding.triggers((trigger, entity, v, target) -> triggered.add(trigger + ":" + (target == player)));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private void playerAt(double blocks) {
        when(player.getLocation()).thenAnswer(i -> new Location(world, 0.5 + blocks, 64, 0.5));
    }

    private void hide() {
        hiding.tick(zombie, variant);
        assertTrue(hiding.hidden(zombie));
    }

    @Test
    void staysStillAndSilentWhileHidden() {
        hide();
        assertFalse(zombie.isAware());
        assertTrue(zombie.isSilent());
        assertEquals("hide", hiding.animation(zombie, variant));
        assertFalse(hiding.once(zombie));
    }

    private boolean burns(EntityCombustEvent event) {
        hiding.onCombust(event);
        return !event.isCancelled();
    }

    /** Por evento: en Paper 26.1 el zombi arde igual con setShouldBurnInDay(false). */
    @Test
    void theSunDoesNotBurnItWhileHidden() {
        assertTrue(burns(new EntityCombustEvent(zombie, 8f)));
        hide();
        assertFalse(burns(new EntityCombustEvent(zombie, 8f)));
        assertTrue(burns(new EntityCombustByEntityEvent(player, zombie, 8f)));
    }

    @Test
    void itBurnsIfTheYamlSaysSo() {
        settings = settings(AMBUSH.replace("burns-in-day: false", "burns-in-day: true"));
        hide();
        assertTrue(burns(new EntityCombustEvent(zombie, 8f)));
    }

    @Test
    void wakesAtFourBlocksAndTargetsThePlayer() {
        hide();
        playerAt(4.1);
        hiding.run();
        assertTrue(hiding.hidden(zombie));

        playerAt(3.9);
        hiding.run();
        assertFalse(hiding.hidden(zombie));
        assertTrue(zombie.isAware());
        assertFalse(zombie.isSilent());
        verify(zombie).setTarget(player);
    }

    @Test
    void aSneakingPlayerGetsCloser() {
        hide();
        playerAt(3);
        when(player.isSneaking()).thenReturn(true);
        hiding.run();
        assertTrue(hiding.hidden(zombie));

        when(player.isSneaking()).thenReturn(false);
        hiding.run();
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void noLineOfSightNoAmbush() {
        hide();
        playerAt(2);
        when(zombie.hasLineOfSight(player)).thenReturn(false);
        hiding.run();
        assertTrue(hiding.hidden(zombie));
    }

    @Test
    void creativeAndSpectatorDoNotWakeIt() {
        hide();
        playerAt(1);
        for (GameMode mode : List.of(GameMode.CREATIVE, GameMode.SPECTATOR)) {
            when(player.getGameMode()).thenReturn(mode);
            hiding.run();
            assertTrue(hiding.hidden(zombie), mode.name());
        }
    }

    @Test
    void aHitWakesItAgainstTheAttacker() {
        hide();
        EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getEntity()).thenReturn(zombie);
        when(hit.getDamager()).thenReturn(player);
        when(zombie.getHealth()).thenReturn(20.0);
        when(hit.getFinalDamage()).thenReturn(3.0);
        hiding.onDamage(hit);
        assertFalse(hiding.hidden(zombie));
        verify(zombie).setTarget(player);
    }

    @Test
    void aHitCanBeIgnoredFromYaml() {
        settings = settings(AMBUSH.replace("reveal: {", "reveal: {on-damage: false, on-click: false, "));
        hide();
        EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getEntity()).thenReturn(zombie);
        when(hit.getDamager()).thenReturn(player);
        when(zombie.getHealth()).thenReturn(20.0);
        hiding.onDamage(hit);
        hiding.onClick(new PlayerInteractEntityEvent(player, zombie));
        assertTrue(hiding.hidden(zombie));
    }

    @Test
    void aClickWakesIt() {
        hide();
        hiding.onClick(new PlayerInteractEntityEvent(player, zombie));
        assertFalse(hiding.hidden(zombie));
        verify(zombie).setTarget(player);
    }

    @Test
    void noOtherTargetWhileHidden() {
        hide();
        EntityTargetEvent golem = new EntityTargetEvent(zombie, mock(LivingEntity.class),
                EntityTargetEvent.TargetReason.CUSTOM);
        hiding.onTarget(golem);
        assertTrue(golem.isCancelled());

        hiding.reveal(zombie, player);
        EntityTargetEvent after = new EntityTargetEvent(zombie, player, EntityTargetEvent.TargetReason.CUSTOM);
        hiding.onTarget(after);
        assertFalse(after.isCancelled());
    }

    private boolean targets(EntityTargetEvent.TargetReason reason) {
        EntityTargetEvent event = new EntityTargetEvent(zombie, player, reason);
        hiding.onTarget(event);
        return !event.isCancelled();
    }

    /** Un zombi ve a 35 bloques: sin este margen perseguiría al jugador antes de llegar a esconderse. */
    @Test
    void hasTimeToHideBeforeLookingForPrey() {
        settings = settings(AMBUSH + "settle-seconds: 3\n");
        hiding.enter(zombie);
        assertFalse(targets(EntityTargetEvent.TargetReason.CLOSEST_PLAYER));
        assertTrue(targets(EntityTargetEvent.TargetReason.TARGET_ATTACKED_ENTITY));
        now += 3000;
        assertTrue(targets(EntityTargetEvent.TargetReason.CLOSEST_PLAYER));
    }

    @Test
    void withoutSettleSecondsItHuntsAtOnce() {
        hiding.enter(zombie);
        assertTrue(targets(EntityTargetEvent.TargetReason.CLOSEST_PLAYER));
    }

    @Test
    void losingTheBlockWakesItWithoutAttacking() {
        hide();
        when(below.getType()).thenReturn(Material.AIR);
        hiding.run();
        assertFalse(hiding.hidden(zombie));
        assertTrue(zombie.isAware());
        verify(zombie, never()).setTarget(any());
    }

    @Test
    void hidesAgainOnlyAfterTenCalmSeconds() {
        hide();
        hiding.reveal(zombie, player);
        when(zombie.getTarget()).thenReturn(player);
        now += 60_000;
        hiding.tick(zombie, variant);

        when(zombie.getTarget()).thenReturn(null);
        now += 9_000;
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
        now += 1_500;
        hiding.tick(zombie, variant);
        assertTrue(hiding.hidden(zombie));
    }

    @Test
    void returnAfterZeroMeansNever() {
        settings = settings(AMBUSH.replace("return-after: 10", "return-after: 0"));
        hide();
        hiding.reveal(zombie, null);
        now += 3_600_000;
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void doesNotHideInFrontOfItsPrey() {
        playerAt(3);
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void withoutModelItDoesNotHide() {
        modeled.clear();
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void onlyOnItsBlocks() {
        when(below.getType()).thenReturn(Material.STONE);
        when(below.isSolid()).thenReturn(true);
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));

        settings = settings(AMBUSH.replace("[MOSS_BLOCK]", "[ANY]"));
        hide();
    }

    /** Arena de almas y barro: la criatura se hunde y sus pies están dentro del propio bloque. */
    @Test
    void aSunkenFloorCounts() {
        when(feet.getType()).thenReturn(Material.MOSS_BLOCK);
        when(below.getType()).thenReturn(Material.DIRT);
        hide();
    }

    /** Los bloques de verdad con los que se tapa, por la altura a la que están. */
    private Map<Location, BlockDisplay> covers() {
        Map<Location, BlockDisplay> covers = new HashMap<>();
        when(world.spawn(any(Location.class), eq(BlockDisplay.class), any(Consumer.class))).thenAnswer(i -> {
            BlockDisplay display = mock(BlockDisplay.class);
            i.<Consumer<BlockDisplay>>getArgument(2).accept(display);
            covers.put(i.getArgument(0), display);
            return display;
        });
        return covers;
    }

    private BlockData exists(String block) {
        BlockData data = mock(BlockData.class);
        bukkit.when(() -> Bukkit.createBlockData(block)).thenReturn(data);
        return data;
    }

    @Test
    void itIsCoveredByRealBlocksFromTheGroundUp() {
        Map<Location, BlockDisplay> covers = covers();
        BlockData stone = exists("stone");
        BlockData snow = exists("snow[layers=2]");
        settings = settings(AMBUSH + "disguise: [STONE, 'snow[layers=2]']\n");
        when(zombie.getLocation()).thenAnswer(i -> new Location(world, 10.5, 64, -3.5, 90, 0));
        hide();

        assertEquals(Set.of(new Location(world, 10, 64, -4), new Location(world, 10, 65, -4)), covers.keySet());
        verify(covers.get(new Location(world, 10, 64, -4))).setBlock(stone);
        verify(covers.get(new Location(world, 10, 65, -4))).setBlock(snow);
        covers.values().forEach(display -> verify(display).setPersistent(false));

        hiding.reveal(zombie, player);
        covers.values().forEach(display -> verify(display).remove());
    }

    /** Un /kill no pasa por la salida: el bloque no puede quedarse ahí solo. */
    @Test
    void theBlocksGoAwayWithIt() {
        Map<Location, BlockDisplay> covers = covers();
        exists("stone");
        settings = settings(AMBUSH + "disguise: [STONE]\n");
        hide();
        hiding.onRemove(new EntityRemoveFromWorldEvent(zombie, world));
        covers.values().forEach(display -> verify(display).remove());
        assertEquals(1, covers.size());
    }

    /** Paper no deja quitar entidades mientras descarga su chunk, y lo grita en la consola. */
    @Test
    void aChunkUnloadingDoesNotRemoveItsCover() {
        Map<Location, BlockDisplay> covers = covers();
        exists("stone");
        settings = settings(AMBUSH + "disguise: [STONE, STONE]\n");
        TempBlocks temp = mock(TempBlocks.class);
        List<Runnable> nextTick = new ArrayList<>();
        doAnswer(i -> nextTick.add(i.getArgument(0))).when(temp).nextTick(any());
        hiding.tempBlocks(temp);
        hide();
        assertEquals(2, covers.size());

        hiding.onRemove(new EntityRemoveFromWorldEvent(zombie, world));
        assertFalse(hiding.hidden(zombie));
        covers.values().forEach(display -> verify(display, never()).remove());

        // Uno se fue con su chunk; el otro sigue ahí y hay que quitarlo.
        List<BlockDisplay> displays = List.copyOf(covers.values());
        when(displays.get(1).isValid()).thenReturn(true);
        nextTick.forEach(Runnable::run);
        verify(displays.get(0), never()).remove();
        verify(displays.get(1)).remove();
    }

    /** Lo avisa validate; en el juego, sin ese bloque y sin llenar la consola. */
    @Test
    void aBlockThatDoesNotExistIsSkipped() {
        Map<Location, BlockDisplay> covers = covers();
        bukkit.when(() -> Bukkit.createBlockData("piedraa")).thenThrow(new IllegalArgumentException());
        settings = settings(AMBUSH + "disguise: [piedraa]\n");
        hide();
        assertEquals(Map.of(), covers);
    }

    /** Los bloques no la siguen: si la empujan fuera, se le acabó el escondite. */
    @Test
    void beingPushedOutOfItsBlockWakesIt() {
        hide();
        Block next = mock(Block.class);
        when(next.getType()).thenReturn(Material.AIR);
        when(next.getRelative(anyInt(), anyInt(), anyInt())).thenReturn(below);
        when(world.getBlockAt(any(Location.class))).thenReturn(next);
        hiding.run();
        assertFalse(hiding.hidden(zombie));
        verify(zombie, never()).setTarget(any());
    }

    // ============ Dentro de un bloque que ya estaba ============

    private static final String TRUNK = AMBUSH.replace("[MOSS_BLOCK]", "[DIRT, GRASS_BLOCK]") + """
            disguise: [BIRCH_LOG]
            replace: {blocks: [BIRCH_LOG], height: 3, radius: 6, topped-by: [BIRCH_LEAVES], seconds: 10}
            """;

    private final TempBlocks temp = mock(TempBlocks.class);
    private final Map<List<Integer>, Block> grid = new HashMap<>();

    private Block at(int x, int y, int z) {
        Block known = grid.get(List.of(x, y, z));
        if (known != null) {
            return known;
        }
        Block block = mock(Block.class);
        grid.put(List.of(x, y, z), block);
        when(block.getType()).thenReturn(y < 64 ? Material.GRASS_BLOCK : Material.AIR);
        when(block.getLocation()).thenAnswer(i -> new Location(world, x, y, z));
        when(block.getWorld()).thenReturn(world);
        when(block.getRelative(anyInt(), anyInt(), anyInt())).thenAnswer(i ->
                at(x + i.<Integer>getArgument(0), y + i.<Integer>getArgument(1), z + i.<Integer>getArgument(2)));
        return block;
    }

    /** Un árbol de cuatro troncos, y la criatura en (0, 64, 0). */
    private void trunkAt(int x, int z, Material top) {
        for (int y = 64; y < 68; y++) {
            when(at(x, y, z).getType()).thenReturn(Material.BIRCH_LOG);
        }
        when(at(x, 68, z).getType()).thenReturn(top);
    }

    private void forest() {
        settings = settings(TRUNK);
        hiding.tempBlocks(temp);
        when(temp.mayTake(any(), any())).thenReturn(true);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        exists("birch_log");
        Location[] here = {new Location(world, 0.5, 64, 0.5)};
        when(zombie.getLocation()).thenAnswer(i -> here[0].clone());
        when(zombie.getEyeLocation()).thenAnswer(i -> here[0].clone().add(0, 1.7, 0));
        when(zombie.teleport(any(Location.class))).thenAnswer(i -> {
            here[0] = i.getArgument(0);
            return true;
        });
        when(world.getBlockAt(any(Location.class))).thenAnswer(i -> {
            Location l = i.getArgument(0);
            return at(l.getBlockX(), l.getBlockY(), l.getBlockZ());
        });
        when(player.getEyeLocation()).thenAnswer(i -> player.getLocation().add(0, 1.6, 0));
    }

    private List<Block> trunk(int x, int z) {
        return List.of(at(x, 64, z), at(x, 65, z), at(x, 66, z));
    }

    @Test
    void itHidesInsideTheNearestTree() {
        Map<Location, BlockDisplay> covers = covers();
        forest();
        trunkAt(5, 0, Material.BIRCH_LEAVES);
        trunkAt(-3, 1, Material.BIRCH_LEAVES);
        hide();
        assertEquals(new Location(world, -2.5, 64, 1.5), zombie.getLocation());
        assertEquals(Map.of(), covers);
        verify(temp, never()).take(any(), anyLong());
    }

    @Test
    void comingOutTakesThatPartOfTheTrunkAway() {
        forest();
        trunkAt(3, 0, Material.BIRCH_LEAVES);
        hide();
        hiding.reveal(zombie, player);
        for (Block block : trunk(3, 0)) {
            verify(temp).take(block, 200);
        }
        verify(temp, never()).take(eq(at(3, 67, 0)), anyLong());
    }

    /** El pilar de una casa no acaba en hojas. Sin árbol que valga, se tapa con lo suyo. */
    @Test
    void aPillarIsNotATree() {
        Map<Location, BlockDisplay> covers = covers();
        forest();
        trunkAt(3, 0, Material.OAK_PLANKS);
        hide();
        assertEquals(0.5, zombie.getLocation().getX());
        assertEquals(1, covers.size());
    }

    @Test
    void aProtectedTreeIsLeftAlone() {
        covers();
        forest();
        trunkAt(3, 0, Material.BIRCH_LEAVES);
        when(temp.mayTake(any(), any())).thenReturn(false);
        hide();
        assertEquals(0.5, zombie.getLocation().getX());
    }

    @Test
    void itDoesNotJumpIntoATreeNextToSomeone() {
        covers();
        forest();
        trunkAt(5, 0, Material.BIRCH_LEAVES);
        playerAt(7);
        hide();
        assertEquals(0.5, zombie.getLocation().getX());
    }

    @Test
    void choppingItsTreeWakesIt() {
        forest();
        trunkAt(3, 0, Material.BIRCH_LEAVES);
        hide();
        when(at(3, 65, 0).getType()).thenReturn(Material.AIR);
        hiding.run();
        assertFalse(hiding.hidden(zombie));
        verify(temp, never()).take(eq(at(3, 65, 0)), anyLong());
        verify(temp).take(at(3, 64, 0), 200);
    }

    /** Desde dentro de un bloque no hay línea de visión: cuenta ver su tronco. */
    @Test
    void itNoticesWhoeverSeesItsTrunk() {
        forest();
        trunkAt(3, 0, Material.BIRCH_LEAVES);
        hide();
        when(zombie.hasLineOfSight(player)).thenReturn(false);
        playerAt(6);
        hiding.run();
        assertTrue(hiding.hidden(zombie));

        when(world.rayTraceBlocks(any(), any(), anyDouble(), any(), anyBoolean()))
                .thenReturn(new RayTraceResult(new Vector(), at(3, 65, 0), BlockFace.EAST));
        hiding.run();
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void itDoesNotSuffocateInThere() {
        forest();
        trunkAt(3, 0, Material.BIRCH_LEAVES);
        hide();
        EntityDamageEvent inside = suffocation();
        hiding.onSuffocate(inside);
        verify(inside).setCancelled(true);
    }

    /** Se guarda dentro del tronco: al cargar sale andando y lo roza con los ojos ya en el aire. */
    @Test
    void norWhileItWalksOutAfterARestart() {
        forest();
        assertEquals(Material.AIR, zombie.getEyeLocation().getBlock().getType());
        EntityDamageEvent loading = suffocation();
        hiding.onSuffocate(loading);
        verify(loading).setCancelled(true);
    }

    @Test
    void theOthersSuffocateAsUsual() {
        EntityDamageEvent event = suffocation();
        hiding.onSuffocate(event);
        verify(event, never()).setCancelled(true);
    }

    @Test
    void itDoesNotLoadChunksLookingForTrees() {
        covers();
        forest();
        trunkAt(-3, 0, Material.BIRCH_LEAVES);
        when(world.isChunkLoaded(-1, 0)).thenReturn(false);
        hide();
        assertEquals(0.5, zombie.getLocation().getX());
        verify(at(-3, 64, 0), never()).getType();
    }

    private EntityDamageEvent suffocation() {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(zombie);
        when(event.getCause()).thenReturn(EntityDamageEvent.DamageCause.SUFFOCATION);
        return event;
    }

    /** Otro plugin la dejó sin IA: no es nuestra para despertarla después. */
    @Test
    void aMobAlreadyWithoutAiIsLeftAlone() {
        zombie.setAware(false);
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void recoverUndoesOnlyWhatItChanged() {
        zombie.setSilent(true);
        hide();
        hiding.recover(zombie);
        assertTrue(zombie.isAware());
        assertTrue(zombie.isSilent());
        assertFalse(hiding.hidden(zombie));
    }

    /** Reinicio: la marca va en la criatura, así que una instancia nueva la deja como estaba. */
    @Test
    void aRestartDoesNotLeaveItFrozen() {
        hide();
        new Hiding(runtime, v -> settings, () -> now).recover(zombie);
        assertTrue(zombie.isAware());
        assertFalse(zombie.isSilent());
    }

    @Test
    void shuttingDownWakesEveryone() {
        hide();
        hiding.recoverAll();
        assertTrue(zombie.isAware());
        assertEquals(List.of("HIDE:false"), triggered);
    }

    @Test
    void aReloadWithoutHideWakesIt() {
        hide();
        settings = null;
        hiding.run();
        assertTrue(zombie.isAware());
        assertFalse(hiding.hidden(zombie));
    }

    @Test
    void revealAndHideRunTheirSkills() {
        hide();
        hiding.reveal(zombie, player);
        assertEquals(List.of("HIDE:false", MobTrigger.REVEAL + ":true"), triggered);
    }

    @Test
    void theRevealAnimationPlaysOnce() {
        hide();
        hiding.reveal(zombie, player);
        assertEquals("reveal", hiding.animation(zombie, variant));
        assertTrue(hiding.once(zombie));
        now += 700;
        assertNull(hiding.animation(zombie, variant));
        assertFalse(hiding.once(zombie));
    }

    @Test
    void alignsToItsBlock() {
        settings = settings(AMBUSH + "align-to-block: true\n");
        when(zombie.getLocation()).thenAnswer(i -> new Location(world, 10.9, 64, -3.2, 130, 0));
        hide();
        verify(zombie).teleport(new Location(world, 10.5, 64, -3.5, 90, 0));
    }

    /** A medio paso conservaría el impulso y se deslizaría ya disfrazada. */
    @Test
    void doesNotHideWhileWalking() {
        when(zombie.getVelocity()).thenReturn(new Vector(0.06, 0, 0));
        hiding.tick(zombie, variant);
        assertFalse(hiding.hidden(zombie));
    }

    /** Se guarda despierta: si luego quitan el plugin, no queda una criatura congelada en el mundo. */
    @Test
    void anUnloadedChunkSavesItAwake() {
        hide();
        EntitiesUnloadEvent unload = mock(EntitiesUnloadEvent.class);
        when(unload.getEntities()).thenReturn(List.of(zombie));
        hiding.onUnload(unload);
        assertTrue(zombie.isAware());
        assertFalse(hiding.hidden(zombie));
    }

    /** Golpe mortal: suena la muerte, pero no hay salida ni habilidades. */
    @Test
    void aKillingBlowOnlyRestoresIt() {
        hide();
        EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getEntity()).thenReturn(zombie);
        when(hit.getDamager()).thenReturn(player);
        when(zombie.getHealth()).thenReturn(2.0);
        when(hit.getFinalDamage()).thenReturn(8.0);
        hiding.onDamage(hit);
        assertFalse(zombie.isSilent());
        assertEquals(List.of("HIDE:false"), triggered);
    }

    @Test
    void twoDoNotShareABlock() {
        hide();
        Zombie other = mock(Zombie.class);
        UUID otherId = UUID.randomUUID();
        modeled.add(otherId);
        PersistentDataContainer empty = mock(PersistentDataContainer.class);
        when(other.getUniqueId()).thenReturn(otherId);
        when(other.getPersistentDataContainer()).thenReturn(empty);
        when(other.getWorld()).thenReturn(world);
        when(other.getPassengers()).thenReturn(List.of());
        when(other.isOnGround()).thenReturn(true);
        when(other.isAware()).thenReturn(true);
        when(other.getVelocity()).thenReturn(new Vector());
        when(other.getLocation()).thenAnswer(i -> new Location(world, 0.2, 64, 0.8));
        hiding.tick(other, variant);
        assertFalse(hiding.hidden(other));
    }
}
