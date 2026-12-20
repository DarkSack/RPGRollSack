package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.entity.Pathfinder;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** {@code flee:} en un rasgo: se aparta del jugador que se acerca. */
class FleeTest {

    private final World world = mock(World.class);
    private final Cow deer = mock(Cow.class);
    private final Player player = mock(Player.class);
    private final List<Location> wanted = new ArrayList<>();
    private int blockedTries;

    @BeforeEach
    void setUp() {
        Pathfinder paths = mock(Pathfinder.class);
        when(paths.moveTo(any(Location.class), anyDouble())).thenAnswer(call -> {
            assertEquals(1.4, call.<Double>getArgument(1));
            wanted.add(call.getArgument(0));
            return wanted.size() > blockedTries;
        });
        when(deer.getPathfinder()).thenReturn(paths);
        when(deer.getWorld()).thenReturn(world);
        when(deer.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 0));
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(world.getPlayers()).thenReturn(List.of(player));
        at(6);
    }

    private void at(double x) {
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, 64, 0));
    }

    private void tick(String more) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: flee, flee: {distance: 10, sneaking-distance: 4, speed: 1.4" + more + "}}");
        TraitDefinition trait = new TraitParser().parse(yaml);
        assertTrue(trait.periodic());
        new YamlTrait(trait, mock(MobContextTags.class)).onTick(deer, mock(VariantDefinition.class));
    }

    @Test
    void fleesFromAStandingPlayer() throws Exception {
        tick("");
        assertEquals(1, wanted.size());
        assertEquals(-10, wanted.getFirst().getX(), 1e-6);
        assertEquals(64, wanted.getFirst().getY(), 1e-6);
        at(11);
        tick("");
        assertEquals(1, wanted.size());
    }

    @Test
    void sneakingGetsCloser() throws Exception {
        when(player.isSneaking()).thenReturn(true);
        tick("");
        assertEquals(0, wanted.size());
        at(3);
        tick("");
        assertEquals(1, wanted.size());
    }

    @Test
    void creativeDoesNotScareIt() throws Exception {
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        tick("");
        when(player.getGameMode()).thenReturn(GameMode.SPECTATOR);
        tick("");
        assertEquals(0, wanted.size());
    }

    @Test
    void aLeashedOneDoesNotRun() throws Exception {
        when(deer.isLeashed()).thenReturn(true);
        tick("");
        assertEquals(0, wanted.size());
    }

    /** Con una pared detrás prueba hacia los lados. */
    @Test
    void cornered() throws Exception {
        blockedTries = 2;
        tick("");
        assertEquals(3, wanted.size());
        assertTrue(wanted.stream().allMatch(to -> to.getX() < -6), "" + wanted);
        assertTrue(wanted.get(1).getZ() * wanted.get(2).getZ() < 0, "" + wanted);
    }

    @Test
    void birdsGoUp() throws Exception {
        tick(", up: 5");
        assertEquals(69, wanted.getFirst().getY(), 1e-6);
    }

    /** Con el jugador justo encima no hay dirección contraria: cualquiera vale, pero no un destino roto. */
    @Test
    void aPlayerOnTopOfIt() throws Exception {
        at(0);
        tick("");
        assertTrue(Double.isFinite(wanted.getFirst().getX()) && Double.isFinite(wanted.getFirst().getZ()));
    }
}
