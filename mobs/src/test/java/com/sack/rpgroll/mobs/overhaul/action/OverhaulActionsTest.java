package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.BuiltinMobActions;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Bukkit;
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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OverhaulActionsTest {

    private final ActionRegistry registry = new ActionRegistry(mock(Plugin.class));
    private final World world = mock(World.class);
    private final Spider spider = mock(Spider.class);
    private final Player player = mock(Player.class);
    private final Logger logger = mock(Logger.class);

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(logger);
        BuiltinMobActions.registerAll(registry, plugin);
        OverhaulActions.registerAll(registry, mock(TempBlocks.class));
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
}
