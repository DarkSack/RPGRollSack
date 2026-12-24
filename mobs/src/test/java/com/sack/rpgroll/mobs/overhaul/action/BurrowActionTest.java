package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.flight.Sky;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class BurrowActionTest {

    private final World world = mock(World.class);
    private final FakeMob<Husk> boss = new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 900.0));
    private final ActiveMobState state = new ActiveMobState(boss.entity.getUniqueId(), "serpent", List.of());
    private final TreeMap<Long, List<Runnable>> later = new TreeMap<>();
    private final List<String> log = new ArrayList<>();
    private Location at = new Location(world, 0, 64, 0, 90, 0);
    private double room = 24;
    private boolean floor = true;
    private final Sky sky = new Sky() {
        @Override
        public Location floor(Location point) {
            Location ground = point.clone();
            ground.setY(64);
            return floor ? ground : null;
        }

        @Override
        public double above(Location feet, double height) {
            return room;
        }
    };
    private final BurrowAction burrow = new BurrowAction(id -> Optional.of(state), sky,
            (task, delay) -> later.computeIfAbsent(delay, key -> new ArrayList<>()).add(task),
            (mob, hidden) -> log.add("partes " + hidden), mob -> log.add("modelo"));
    private MockedStatic<ModelsIntegration> models;

    @BeforeEach
    void open() {
        models = mockStatic(ModelsIntegration.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(mock(Block.class));
        when(world.getBlockAt(any(Location.class))).thenReturn(mock(Block.class));
        when(boss.entity.getHeight()).thenReturn(2.0);
        when(boss.entity.getLocation()).thenAnswer(call -> at.clone());
        when(boss.entity.teleport(any(Location.class))).thenAnswer(call -> {
            at = call.getArgument(0);
            return true;
        });
    }

    @AfterEach
    void close() {
        models.close();
    }

    private void dig(String duration) {
        burrow.run(new MobAction("BURROW", Map.of("duration", duration)),
                new MobActionContext(boss.entity, null, null, List.of(new Location(world, 9, 64.2, 3))));
    }

    private void pass() {
        List.copyOf(later.values()).forEach(tasks -> tasks.forEach(Runnable::run));
    }

    @Test
    void goesUnderAndComesOutOnTheMark() {
        dig("1500ms");
        assertTrue(state.buried());
        assertTrue(state.invulnerable());
        assertEquals(List.of("partes true"), log);
        assertEquals(30, later.lastKey());
        assertEquals(0, at.getX());

        pass();
        assertFalse(state.buried());
        assertFalse(state.invulnerable());
        assertEquals(new Location(world, 9, 64, 3, 90, 0), at);
        assertEquals(List.of("partes true", "modelo", "partes false"), log);
    }

    @Test
    void neverMoreThanFiveSeconds() {
        dig("60s");
        assertEquals(100, later.lastKey());
    }

    @Test
    void withoutRoomItComesOutWhereItWas() {
        room = 1;
        dig("1s");
        pass();
        assertEquals(0, at.getX());
        assertFalse(state.buried());

        room = 24;
        floor = false;
        dig("1s");
        pass();
        assertEquals(0, at.getX());
    }

    @Test
    void deadUnderTheGroundItStaysThere() {
        dig("1s");
        when(boss.entity.isValid()).thenReturn(false);
        pass();
        assertFalse(state.buried());
        assertEquals(List.of("partes true"), log);
    }

    @Test
    void notTwiceAtOnce() {
        dig("1s");
        dig("1s");
        assertEquals(List.of("partes true"), log);
    }

}
