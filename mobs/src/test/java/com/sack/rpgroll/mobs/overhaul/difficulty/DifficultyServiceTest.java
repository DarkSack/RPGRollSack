package com.sack.rpgroll.mobs.overhaul.difficulty;

import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.OverhaulConfig;
import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.rarity.MobRarities;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DifficultyServiceTest {

    private final World world = mock(World.class);
    private final MobRarities rarities = mock(MobRarities.class);
    private final List<Player> players = new ArrayList<>();
    private MockedStatic<VariantApplier> attributes;
    private DifficultySettings settings = DifficultySettingsTest.settings("dimensions: {NETHER: 1.6}");
    private boolean on = true;
    private int level = 0;
    private DifficultyService service;
    private FakeMob<Zombie> zombie;

    @BeforeEach
    void setUp() {
        attributes = FakeMob.attributes();
        when(world.getName()).thenReturn("w");
        when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        when(world.getPlayers()).thenReturn(players);
        when(rarities.eligible(any(), any())).thenReturn(true);
        service = new DifficultyService(() -> on, () -> settings, () -> EliteRules.Limits.DEFAULTS, rarities,
                at -> Set.of(), player -> OptionalInt.of(level));
        zombie = zombie(20);
    }

    @AfterEach
    void tearDown() {
        attributes.close();
    }

    private FakeMob<Zombie> zombie(double health) {
        return new FakeMob<>(Zombie.class, EntityType.ZOMBIE, world, Map.of("max_health", health, "armor", 2.0));
    }

    private void spawn(FakeMob<?> mob, SpawnReason reason) {
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(mob.entity);
        when(event.getSpawnReason()).thenReturn(reason);
        when(event.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        service.onSpawn(event);
    }

    private EntityDamageByEntityEvent hit(Entity damager, DamageCause cause) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(mock(Player.class));
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenReturn(10.0);
        service.onDamage(event);
        return event;
    }

    @Test
    void healthFollowsTheFactor() {
        spawn(zombie, SpawnReason.NATURAL);
        assertEquals(1.6, service.of(zombie.entity));
        assertEquals(32, zombie.value("max_health"), 1e-9);
        assertEquals(32, zombie.health, 1e-9);
    }

    @Test
    void spectatorsDoNotCount() {
        Player veteran = mock(Player.class);
        when(veteran.getLocation()).thenReturn(new Location(world, 3, 64, 0));
        when(veteran.getGameMode()).thenReturn(GameMode.SPECTATOR);
        players.add(veteran);
        level = 500;
        assertEquals(1, service.at(new Location(world, 0, 64, 0)).group());
        when(veteran.getGameMode()).thenReturn(GameMode.SURVIVAL);
        assertEquals(1.6, service.at(new Location(world, 0, 64, 0)).group());
        when(veteran.getLocation()).thenReturn(new Location(world, 60, 64, 0));
        assertEquals(1, service.at(new Location(world, 0, 64, 0)).group());
    }

    @Test
    void offDoesNothing() {
        spawn(zombie, SpawnReason.NATURAL);
        on = false;
        verify(hit(zombie.entity, DamageCause.ENTITY_ATTACK), never()).setDamage(anyDouble());
        FakeMob<Zombie> other = zombie(20);
        spawn(other, SpawnReason.NATURAL);
        assertEquals(20, other.value("max_health"));
        assertTrue(other.data.isEmpty());
    }

    @Test
    void spawnersAndMobsFilesAreLeftAlone() {
        spawn(zombie, SpawnReason.SPAWNER);
        spawn(zombie, SpawnReason.TRIAL_SPAWNER);
        when(rarities.eligible(any(), any())).thenReturn(false);
        spawn(zombie, SpawnReason.NATURAL);
        assertTrue(zombie.data.isEmpty());
        when(rarities.eligible(any(), any())).thenReturn(true);
        FakeMob<Cow> cow = new FakeMob<>(Cow.class, EntityType.COW, world, Map.of("max_health", 10.0));
        spawn(cow, SpawnReason.NATURAL);
        assertTrue(cow.data.isEmpty());
    }

    @Test
    void anOriginalCountsIfItIsHostile() {
        when(rarities.eligible(any(), any())).thenReturn(false);
        zombie.data.put(FakeMob.key("original"), true);
        spawn(zombie, SpawnReason.CUSTOM);
        assertEquals(1.6, service.of(zombie.entity));
    }

    @Test
    void itsHitsGrowHalf() {
        spawn(zombie, SpawnReason.NATURAL);
        verify(hit(zombie.entity, DamageCause.ENTITY_ATTACK)).setDamage(eq(13, 1e-9));
        verify(hit(zombie.entity, DamageCause.ENTITY_EXPLOSION)).setDamage(eq(13, 1e-9));
    }

    @Test
    void anArrowIsScaledToo() {
        spawn(zombie, SpawnReason.NATURAL);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(zombie.entity);
        verify(hit(arrow, DamageCause.PROJECTILE)).setDamage(eq(13, 1e-9));
    }

    /** Una habilidad trae su cifra escrita en el YAML. */
    @Test
    void scriptedDamageIsNot() {
        spawn(zombie, SpawnReason.NATURAL);
        ScriptedDamage.run(() ->
                verify(hit(zombie.entity, DamageCause.ENTITY_ATTACK), never()).setDamage(anyDouble()));
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(zombie.entity);
        when(arrow.getScoreboardTags()).thenReturn(Set.of(ScriptedDamage.PROJECTILE_TAG));
        verify(hit(arrow, DamageCause.PROJECTILE), never()).setDamage(anyDouble());
    }

    @Test
    void aNormalMobIsNotTouched() {
        verify(hit(zombie.entity, DamageCause.ENTITY_ATTACK), never()).setDamage(anyDouble());
        verify(hit(mock(Player.class), DamageCause.ENTITY_ATTACK), never()).setDamage(anyDouble());
    }

    @Test
    void aReloadDoesNotApplyItTwice() {
        spawn(zombie, SpawnReason.NATURAL);
        zombie.health = 5;
        settings = DifficultySettingsTest.settings("dimensions: {NETHER: 2}");
        spawn(zombie, SpawnReason.NATURAL);
        assertEquals(32, zombie.value("max_health"), 1e-9);
        assertEquals(5, zombie.health);
    }

    /** 400 de vida aguantan 36 s: solo cabe un poco más, y 600 ya se pasan solos. */
    @Test
    void neverBeyondTheEnduranceLimit() {
        FakeMob<Zombie> big = zombie(400);
        spawn(big, SpawnReason.NATURAL);
        assertEquals(495, big.value("max_health"), 2);
        FakeMob<Zombie> huge = zombie(600);
        spawn(huge, SpawnReason.NATURAL);
        assertEquals(600, huge.value("max_health"));
        assertEquals(1, service.of(huge.entity));
    }

    @Test
    void anEasyPlaceIsNotRaisedByTheLimit() {
        settings = DifficultySettingsTest.settings("dimensions: {NETHER: 0.8}");
        spawn(zombie, SpawnReason.NATURAL);
        assertEquals(16, zombie.value("max_health"), 1e-9);
    }

    @Test
    void experienceFollowsTheFactor() {
        spawn(zombie, SpawnReason.NATURAL);
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn((LivingEntity) zombie.entity);
        when(event.getDroppedExp()).thenReturn(5);
        service.onDeath(event);
        verify(event).setDroppedExp(8);
        settings = DifficultySettingsTest.settings("dimensions: {NETHER: 1.6}\nexperience: false");
        EntityDeathEvent second = mock(EntityDeathEvent.class);
        when(second.getEntity()).thenReturn((LivingEntity) zombie.entity);
        service.onDeath(second);
        verify(second, never()).setDroppedExp(anyInt());
    }

    /** Y también en una instalación nueva. */
    @Test
    void updatingAServerKeepsItOff() {
        assertTrue(OverhaulConfig.OFF_AT_FIRST.contains("overhaul.difficulty"));
        assertFalse(YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"))
                .getBoolean("overhaul.difficulty", true));
    }

}
