package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.BuiltinMobActions;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.potion.PotionEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.entity.Spider;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OverhaulActionsTest {

    private final ActionRegistry registry = new ActionRegistry(mock(Plugin.class));
    private static final PotionEffect EFFECT = mock(PotionEffect.class);
    private final World world = mock(World.class);
    private final Spider spider = mock(Spider.class);
    private final Player player = mock(Player.class);
    private final Logger logger = mock(Logger.class);
    private final TempBlocks temp = mock(TempBlocks.class);
    /** Lo pendiente, por los ticks que pidió esperar. */
    private final Map<Long, Runnable> later = new HashMap<>();

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(logger);
        BuiltinMobActions.registerAll(registry, plugin, new Minions(plugin));
        OverhaulActions.registerAll(registry, temp);
        doAnswer(call -> later.put(call.<Long>getArgument(1), call.getArgument(0))).when(temp).later(any(), anyLong());
        when(spider.getWorld()).thenReturn(world);
        when(spider.getLocation()).thenAnswer(i -> new Location(world, 0, 64, 0));
        when(player.getLocation()).thenAnswer(i -> new Location(world, 3, 70, 4));
    }

    private void run(String type, Map<String, String> params, Player target) {
        registry.executeAll(List.of(new MobAction(type, params)), new MobActionContext(spider, null, target, ""));
    }

    @Test
    void leapGoesTowardTheTarget() {
        run("LEAP", Map.of("strength", "2", "vertical", "0.5"), player);
        ArgumentCaptor<Vector> velocity = ArgumentCaptor.forClass(Vector.class);
        verify(spider).setVelocity(velocity.capture());
        assertEquals(1.2, velocity.getValue().getX(), 1e-9);
        assertEquals(0.5, velocity.getValue().getY(), 1e-9);
        assertEquals(1.6, velocity.getValue().getZ(), 1e-9);
    }

    /** Con la física del juego, tras esos ticks está donde apuntó. */
    @Test
    void aimedLeapLandsWhereItAimed() {
        for (double[] to : new double[][] {{8, 0, 3}, {-5, 2, 0}, {2, -3, 11}}) {
            var v = OverhaulActions.aimed(to[0], to[1], to[2], 20);
            double x = 0;
            double y = 0;
            double z = 0;
            for (int i = 0; i < 20; i++) {
                x += v.getX();
                y += v.getY();
                z += v.getZ();
                double drag = i == 0 ? 0.6 * 0.91 : 0.91;
                v.setX(v.getX() * drag).setZ(v.getZ() * drag).setY((v.getY() - 0.08) * 0.98);
            }
            assertEquals(to[0], x, 0.01);
            assertEquals(to[1], y, 0.01);
            assertEquals(to[2], z, 0.01);
        }
    }

    @Test
    void leapWithoutTargetDoesNothing() {
        run("LEAP", Map.of(), null);
        verify(spider, never()).setVelocity(any());
    }

    @Test
    void everyActionOfTheOverhaulIsListed() {
        ActionRegistry own = new ActionRegistry(mock(Plugin.class));
        OverhaulActions.registerAll(own, mock(TempBlocks.class));
        assertEquals(own.types(), Set.copyOf(OverhaulActions.TYPES));
        assertTrue(own.types().containsAll(List.of("LEAP", "POTION")));
    }

    /** Una bruja lanza de lejos: su nube va a los pies de la presa, no a los suyos. */
    @Test
    void aCloudCanBePutOnTheTarget() {
        MobActionContext context = new MobActionContext(spider, null, player, "");
        assertEquals(70, OverhaulActions.center(new MobAction("EFFECT_CLOUD", Map.of("at", "target")), context).getY());
        assertEquals(64, OverhaulActions.center(new MobAction("EFFECT_CLOUD", Map.of()), context).getY());
        MobActionContext alone = new MobActionContext(spider, null, null, "");
        assertEquals(64, OverhaulActions.center(new MobAction("EFFECT_CLOUD", Map.of("at", "target")), alone).getY());
    }

    @Test
    void blockParticlesUseTheirBlock() {
        BlockData moss = mock(BlockData.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createBlockData(Material.MOSS_BLOCK)).thenReturn(moss);
            run("PARTICLE", Map.of("particle", "BLOCK", "particle-block", "MOSS_BLOCK", "count", "30"), null);
        }
        verify(world).spawnParticle(eq(Particle.BLOCK), any(Location.class), eq(30), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), eq(moss));
        verify(logger, never()).warning(any(String.class));
    }

    @Test
    void aBlockParticleWithoutBlockSaysWhatIsMissing() {
        run("PARTICLE", Map.of("particle", "BLOCK"), null);
        verify(logger).warning(contains("particle-block"));
    }

    private void nearby(LivingEntity... entities) {
        when(spider.getNearbyEntities(anyDouble(), anyDouble(), anyDouble())).thenReturn(List.of(entities));
        when(world.getNearbyEntities(any(Location.class), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(entities));
    }

    /** Corre el reloj de una sola tarea que se va reprogramando. @return ticks hasta que ya no queda nada */
    private long untilDone(Runnable check) {
        long ticks = 0;
        while (!later.isEmpty()) {
            check.run();
            Map.Entry<Long, Runnable> next = later.entrySet().iterator().next();
            later.clear();
            ticks += next.getKey();
            next.getValue().run();
        }
        return ticks;
    }

    @Test
    void potionGoesToItselfOnlyWhenAsked() {
        try (MockedStatic<OverhaulActions> actions = mockStatic(OverhaulActions.class, CALLS_REAL_METHODS)) {
            actions.when(() -> OverhaulActions.potionEffect(any())).thenReturn(EFFECT);
            run("POTION", Map.of("effect", "SPEED"), player);
            verify(player).addPotionEffect(any());
            verify(spider, never()).addPotionEffect(any());
            run("POTION", Map.of("effect", "SPEED", "apply-to", "self"), null);
            verify(spider).addPotionEffect(any());
        }
    }

    @Test
    void alliesAreTheHostileOnes() {
        Zombie zombie = mock(Zombie.class);
        Cow cow = mock(Cow.class);
        when(zombie.getLocation()).thenAnswer(i -> new Location(world, 1, 64, 0));
        when(cow.getLocation()).thenAnswer(i -> new Location(world, 1, 64, 0));
        when(player.getLocation()).thenAnswer(i -> new Location(world, 1, 64, 0));
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        nearby(zombie, cow, player, spider);
        try (MockedStatic<OverhaulActions> actions = mockStatic(OverhaulActions.class, CALLS_REAL_METHODS)) {
            actions.when(() -> OverhaulActions.potionEffect(any())).thenReturn(EFFECT);
            run("POTION_AREA", Map.of("effect", "STRENGTH", "allies", "true", "damage", "5", "fire-ticks", "20"), player);
        }
        verify(zombie).addPotionEffect(any());
        verify(zombie, never()).damage(anyDouble(), any(Entity.class));
        verify(zombie, never()).setFireTicks(anyInt());
        verify(cow, never()).addPotionEffect(any());
        verify(player, never()).addPotionEffect(any());
        verify(spider, never()).addPotionEffect(any());
    }

    /** Suelo llano a la altura del jugador. */
    private void floor() {
        when(spider.isValid()).thenReturn(true);
        when(player.isValid()).thenReturn(true);
        when(world.getMinHeight()).thenReturn(-64);
        when(player.getWorld()).thenReturn(world);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
            Block block = mock(Block.class);
            boolean ground = call.<Integer>getArgument(1) < 70;
            when(block.getType()).thenReturn(ground ? Material.STONE : Material.AIR);
            when(block.isSolid()).thenReturn(ground);
            when(block.isPassable()).thenReturn(!ground);
            return block;
        });
    }

    @Test
    void blinkKeepsItsDistance() {
        floor();
        for (int i = 0; i < 20; i++) {
            run("BLINK_NEAR", Map.of("min-distance", "3", "max-distance", "5", "warn-ticks", "10"), player);
            assertEquals(Set.of(10L), later.keySet());
            later.remove(10L).run();
        }
        ArgumentCaptor<Location> to = ArgumentCaptor.forClass(Location.class);
        verify(spider, times(20)).teleport(to.capture());
        for (Location at : to.getAllValues()) {
            double distance = Math.hypot(at.getX() - 3.5, at.getZ() - 4.5);
            assertTrue(distance >= 3 && distance <= 5, () -> "a " + distance);
            assertEquals(70, at.getY());
        }
    }

    @Test
    void blinkWithoutTargetDoesNothing() {
        run("BLINK_NEAR", Map.of(), null);
        assertTrue(later.isEmpty());
        floor();
        run("BLINK_NEAR", Map.of(), player);
        when(spider.isValid()).thenReturn(false);
        later.remove(10L).run();
        verify(spider, never()).teleport(any(Location.class));
    }

    private void inTheBlast() {
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getLocation()).thenAnswer(i -> new Location(world, 2, 64, 0));
        nearby(player);
    }

    @Test
    void blastWarnsBeforeItHurts() {
        inTheBlast();
        run("BLAST", Map.of("radius", "3", "damage", "8", "fuse-ticks", "30", "particle", "FLAME"), player);
        long ticks = untilDone(() -> verify(player, never()).damage(anyDouble(), any(Entity.class)));
        assertEquals(30, ticks);
        verify(player).damage(8, spider);
        verify(world, atLeast(6 * 8)).spawnParticle(eq(Particle.FLAME), any(Location.class), eq(1), anyDouble(),
                anyDouble(), anyDouble(), anyDouble());
        verify(world, never()).createExplosion(any(Location.class), anyFloat(), anyBoolean(), anyBoolean(), any());
    }

    /** Que se vea y se oiga cuándo acaba, no solo que el círculo desaparezca. */
    @Test
    void blastEndsWithABang() {
        inTheBlast();
        run("BLAST", Map.of("fuse-ticks", "30", "end-particle", "EXPLOSION", "end-sound", "entity.generic.explode"),
                player);
        untilDone(() -> verify(world, never()).playSound(any(Location.class), anyString(), anyFloat(), anyFloat()));
        verify(world).playSound(any(Location.class), eq("entity.generic.explode"), anyFloat(), anyFloat());
        verify(world).spawnParticle(eq(Particle.EXPLOSION), any(Location.class), anyInt(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble());
    }

    /** Quien se aparta a tiempo no recibe nada. */
    @Test
    void blastMissesWhoLeft() {
        inTheBlast();
        run("BLAST", Map.of("radius", "3"), player);
        when(player.getLocation()).thenAnswer(i -> new Location(world, 4, 64, 0));
        untilDone(() -> { });
        verify(player, never()).damage(anyDouble(), any(Entity.class));
    }

    @Test
    void blastWorksWithoutAKiller() {
        inTheBlast();
        run("BLAST", Map.of("damage", "8"), null);
        when(spider.isDead()).thenReturn(true);
        when(spider.isValid()).thenReturn(false);
        // El cuerpo ya no está donde murió.
        when(spider.getLocation()).thenAnswer(i -> new Location(world, 500, 64, 0));
        untilDone(() -> { });
        verify(player).damage(8, spider);
    }
}
