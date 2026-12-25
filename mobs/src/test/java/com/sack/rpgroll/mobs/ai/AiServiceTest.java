package com.sack.rpgroll.mobs.ai;

import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.entity.ai.MobGoals;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.ai.AiRules.Origin;
import com.sack.rpgroll.mobs.ai.Mind.Mode;
import com.sack.rpgroll.mobs.core.AIBehaviorDef;
import com.sack.rpgroll.mobs.core.MobBossBarDef;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lo que el cerebro necesita del servidor: quién piensa, quién no, y qué pasa cuando otro plugin se mete. */
class AiServiceTest {

    private final World world = mock(World.class);
    private final MobGoals mobGoals = mock(MobGoals.class);
    private final List<Goal<?>> added = new ArrayList<>();
    private final List<Player> online = new ArrayList<>();
    private final FakeMob<Zombie> fake = new FakeMob<>(Zombie.class, EntityType.ZOMBIE, world, Map.of("max_health", 20.0));
    private final Zombie mob = fake.entity;
    private final Pathfinder path = mock(Pathfinder.class);
    private final Player player = player(5);
    private MockedStatic<Bukkit> bukkit;
    private final MockedStatic<VariantApplier> attributes = FakeMob.attributes();
    private LivingEntity target;
    private boolean refuses;
    private boolean on = true;
    private boolean hidden;
    private boolean airborne;
    private MobDefinition definition;
    private long now = 100_000;
    private AiService service;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void server() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getMobGoals).thenReturn(mobGoals);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(world));
        bukkit.when(() -> Bukkit.getEntity(any())).thenAnswer(call -> mob.getUniqueId().equals(call.getArgument(0)) ? mob : null);
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(call -> online.stream()
                .filter(p -> p.getUniqueId().equals(call.getArgument(0))).findFirst().orElse(null));
        doAnswer(call -> added.add(call.getArgument(2))).when(mobGoals).addGoal(any(), anyInt(), any());
        when(world.getPlayers()).thenReturn(online);
        when(world.getEntitiesByClass(any(Class.class))).thenAnswer(call ->
                call.getArgument(0) == org.bukkit.entity.Mob.class ? List.of(mob) : List.of());
        awake(mob);
        when(mob.getTarget()).thenAnswer(call -> target);
        doAnswer(call -> {
            LivingEntity wanted = call.getArgument(0);
            if (!refuses || wanted == null) {
                target = wanted;
            }
            return null;
        }).when(mob).setTarget(any());
        online.add(player);

        AiManager profiles = mock(AiManager.class);
        when(profiles.get(anyString())).thenAnswer(call -> {
            File file = new File("src/main/resources/ai/" + call.getArgument(0) + ".yml");
            return file.exists() ? Optional.of(new AiParser().parse(YamlConfiguration.loadConfiguration(file)))
                    : Optional.empty();
        });
        AiRules rules = AiRules.from(YamlConfiguration.loadConfiguration(new File("src/main/resources/ai/_rules.yml")));
        service = new AiService(profiles, () -> rules, () -> on, new AiService.Links(
                m -> Optional.ofNullable(definition), m -> Optional.empty(), m -> false, m -> hidden, m -> false,
                m -> null, m -> false, m -> airborne), () -> now, () -> 0.3);
    }

    private void awake(Zombie mob) {
        when(mob.getPathfinder()).thenReturn(path);
        when(mob.hasAI()).thenReturn(true);
        when(mob.isAware()).thenReturn(true);
        when(mob.hasLineOfSight(any(org.bukkit.entity.Entity.class))).thenReturn(true);
        when(mob.getEntitySpawnReason()).thenReturn(SpawnReason.CUSTOM);
        when(mob.getEquipment()).thenReturn(mock(EntityEquipment.class));
        when(mob.getEquipment().getItemInMainHand()).thenReturn(mock(ItemStack.class));
        when(mob.getEquipment().getItemInMainHand().getType()).thenReturn(org.bukkit.Material.AIR);
    }

    @AfterEach
    void close() {
        bukkit.close();
        attributes.close();
    }

    private Player player(double z) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.getWorld()).thenReturn(world);
        when(p.getName()).thenReturn("Ana");
        when(p.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(p.isValid()).thenReturn(true);
        when(p.getLocation()).thenAnswer(call -> new Location(world, 0, 64, z));
        when(p.getInventory()).thenReturn(mock(PlayerInventory.class));
        return p;
    }

    private void arrives() {
        EntityAddToWorldEvent event = mock(EntityAddToWorldEvent.class);
        when(event.getEntity()).thenReturn(mob);
        service.onAdd(event);
        pass(1);
    }

    /** Tantas decisiones como {@code times}. */
    private void pass(int times) {
        for (int i = 0; i < times * 5; i++) {
            service.run();
            now += 100;
        }
    }

    private boolean active(GoalType type) {
        return added.stream().anyMatch(goal -> goal.getTypes().contains(type) && goal.shouldActivate());
    }

    private void own(String... goals) {
        definition = mock(MobDefinition.class);
        when(definition.bossBar()).thenReturn(mock(MobBossBarDef.class));
        when(definition.ai()).thenReturn(new AIBehaviorDef(List.of(goals), 20, 25, 1.2, List.of(), null));
    }

    /** En el aire sigue sabiendo a quién ataca, pero no anda, ni salta, ni busca rutas. */
    @Test
    void whileFlyingItOnlyAims() {
        own("ATTACK_PLAYERS");
        airborne = true;
        arrives();
        pass(20);
        assertEquals(player, service.target(mob));
        assertTrue(service.steering(mob), "que nadie más la mueva");
        verify(path, never()).findPath(any(LivingEntity.class));
        verify(path, never()).moveTo(any(Location.class), org.mockito.ArgumentMatchers.anyDouble());
        verify(mob, never()).setVelocity(any());
    }

    @Test
    void s10_s11_villagersAndGolemsStayWithTheGame() {
        arrives();
        target = mock(Villager.class);
        pass(3);
        assertTrue(target instanceof Villager);
        assertFalse(active(GoalType.TARGET), "sin jugador, elige el juego");
        assertFalse(active(GoalType.MOVE));
    }

    @Test
    void theGameMovesItWhenItJustAttacks() {
        arrives();
        target = player;
        pass(3);
        assertSame(player, service.target(mob));
        assertTrue(active(GoalType.TARGET));
        assertFalse(active(GoalType.MOVE), "morder lo hace el juego");
    }

    @Test
    void s26_s27_notWhileRidingOrHidden() {
        arrives();
        target = player;
        hidden = true;
        pass(3);
        assertNull(service.target(mob));
        assertFalse(active(GoalType.MOVE) || active(GoalType.TARGET));
        hidden = false;
        when(mob.isInsideVehicle()).thenReturn(true);
        pass(2);
        assertNull(service.target(mob));
    }

    @Test
    void s29_nobodyNearCostsNothing() {
        when(player.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 400));
        arrives();
        pass(10);
        verify(mob, never()).hasLineOfSight(any(org.bukkit.entity.Entity.class));
        verify(path, never()).findPath(any(org.bukkit.entity.LivingEntity.class));
    }

    @Test
    void s30_remembersItsPlace() {
        fake.data.put(FakeMob.key("ai_home"), "100.0,64.0,0.0");
        definition = null;
        AiProfile guard = BrainTest.profile("guard");
        AiManager profiles = mock(AiManager.class);
        when(profiles.get(anyString())).thenReturn(Optional.of(guard));
        service = new AiService(profiles, () -> AiRules.from(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/ai/_rules.yml"))), () -> true, new AiService.Links(m -> Optional.empty(),
                m -> Optional.empty(), m -> false, m -> false, m -> false, m -> null), () -> now, () -> 0.3);
        arrives();
        pass(2);
        assertEquals(Mind.Mode.RETURN, service.report(mob).orElseThrow().mode());
    }

    @Test
    void s31_refusedTargetIsNotInsistedOn() {
        own("ATTACK_PLAYERS");
        refuses = true;
        arrives();
        pass(12);
        assertNull(service.target(mob));
        verify(mob, atMost(2)).setTarget(player);
        assertFalse(active(GoalType.TARGET));
    }

    @Test
    void s32_spawnersAndNaturalOnesStayVanilla() {
        for (SpawnReason reason : List.of(SpawnReason.SPAWNER, SpawnReason.TRIAL_SPAWNER, SpawnReason.NATURAL,
                SpawnReason.CHUNK_GEN)) {
            when(mob.getEntitySpawnReason()).thenReturn(reason);
            arrives();
            assertFalse(service.leads(mob), reason.name());
        }
        assertEquals(Origin.PLUGIN, AiService.origin(SpawnReason.CUSTOM));
    }

    @Test
    void ownOnesUseTheirSensesAndNotTheGames() {
        own("ATTACK_PLAYERS", "FLEE");
        arrives();
        EntityTargetLivingEntityEvent closest = new EntityTargetLivingEntityEvent(mob, player, TargetReason.CLOSEST_PLAYER);
        service.onTarget(closest);
        assertTrue(closest.isCancelled());
        EntityTargetLivingEntityEvent golem = new EntityTargetLivingEntityEvent(mob, mock(Villager.class),
                TargetReason.CLOSEST_ENTITY);
        service.onTarget(golem);
        assertFalse(golem.isCancelled());
        pass(3);
        assertSame(player, service.target(mob), "lo tiene delante");
    }

    @Test
    void npcsAndVanishedPlayersDoNotExist() {
        own("ATTACK_PLAYERS");
        when(player.hasMetadata("NPC")).thenReturn(true);
        arrives();
        pass(3);
        assertNull(service.target(mob));
    }

    @Test
    void whatTheMobWritesWins() {
        own("ATTACK_PLAYERS", "FLEE");
        AiProfile adapted = AiService.adapted(BrainTest.profile("brute"), definition.ai());
        assertEquals(20, adapted.senses().sight());
        assertEquals(1.2, adapted.move().speed(), 0.001);
        assertEquals(0.25, adapted.flee().health(), 0.001);
        AiProfile pack = AiService.adapted(BrainTest.profile("pack"), definition.ai());
        assertTrue(pack.senses().track());
        assertEquals(0.8, pack.move().intercept());
        assertTrue(pack.group().surround());
    }

    /** Se adelantaría a un sitio sin suelo: lo persigue el juego, como siempre. */
    @Test
    void s41_nowhereToStandMeansStraight() {
        own("ATTACK_PLAYERS");
        double[] x = {-8};
        double[] walked = {0};
        when(mob.getLocation()).thenAnswer(call -> new Location(world, 0, 64, walked[0]));
        when(player.getLocation()).thenAnswer(call -> new Location(world, x[0], 64, 10));
        arrives();
        for (int i = 0; i < 8 && service.report(mob).orElseThrow().mode() != Mode.INTERCEPT; i++) {
            x[0] += 2;
            walked[0] += 0.5;
            pass(1);
        }
        assertEquals(Mode.INTERCEPT, service.report(mob).orElseThrow().mode());
        assertFalse(service.steering(mob));
        assertEquals(player, mob.getTarget());
    }

    @Test
    void aGoneTargetLeavesNoShift() {
        definition = mock(MobDefinition.class);
        when(definition.bossBar()).thenReturn(mock(MobBossBarDef.class));
        when(definition.ai()).thenReturn(new AIBehaviorDef(List.of("ATTACK_PLAYERS"), 20, 0, 1, List.of(), null, null, 0, "pack"));
        Zombie second = new FakeMob<>(Zombie.class, EntityType.ZOMBIE, world, Map.of("max_health", 20.0)).entity;
        awake(second);
        LivingEntity[] its = {null};
        when(second.getTarget()).thenAnswer(call -> its[0]);
        doAnswer(call -> its[0] = call.getArgument(0)).when(second).setTarget(any());
        bukkit.when(() -> Bukkit.getEntity(any())).thenAnswer(call ->
                mob.getUniqueId().equals(call.getArgument(0)) ? mob : second);
        EntityAddToWorldEvent event = mock(EntityAddToWorldEvent.class);
        when(event.getEntity()).thenReturn(second);
        service.onAdd(event);
        arrives();
        pass(4);
        assertEquals(1, service.shifts());
        online.clear();
        pass(30);
        assertEquals(0, service.shifts());
    }

    @Test
    void guardsAndStatuesKeepTheirGoals() {
        own("PATROL");
        arrives();
        assertFalse(service.leads(mob));
        own("STAY_STILL", "ATTACK_PLAYERS");
        arrives();
        assertFalse(service.leads(mob));
    }

    @Test
    void whoShootsFromAfarIsNotPushedCloser() {
        own("ATTACK_PLAYERS");
        when(definition.ai()).thenReturn(new AIBehaviorDef(List.of("ATTACK_PLAYERS"), 20, 0, 1, List.of(), null, null, 0,
                "archer"));
        when(player.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 10));
        arrives();
        pass(3);
        assertSame(player, service.target(mob));
        assertTrue(service.holds(mob, player));
        assertTrue(active(GoalType.MOVE), "sin arco, la IA del juego lo mandaría a pegar");
        when(player.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 18));
        assertFalse(service.holds(mob, player), "de tan lejos sí se acerca");
        when(player.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 10));
        when(mob.hasLineOfSight(any(org.bukkit.entity.Entity.class))).thenReturn(false);
        assertFalse(service.holds(mob, player), "sin verlo también");
    }

    @Test
    void aGuardGoesBackHome() {
        AiService.guard(mob, new Location(world, 100, 64, 0), 20);
        arrives();
        pass(2);
        assertEquals(Mind.Mode.RETURN, service.report(mob).orElseThrow().mode());
    }

    @Test
    void reconsideredOnesStartAgain() {
        arrives();
        service.reconsider(mob);
        assertFalse(service.leads(mob));
        pass(1);
        assertTrue(service.leads(mob));
    }

    @Test
    void turningItOffLetsGoOfEveryone() {
        arrives();
        assertTrue(service.leads(mob));
        on = false;
        service.run();
        assertFalse(service.leads(mob));
        verify(mobGoals).removeGoal(mob, com.destroystokyo.paper.entity.ai.GoalKey.of(org.bukkit.entity.Mob.class,
                FakeMob.key("ai_move")));
    }

    @Test
    void leavingTheWorldForgetsIt() {
        arrives();
        EntityRemoveFromWorldEvent event = mock(EntityRemoveFromWorldEvent.class);
        when(event.getEntity()).thenReturn(mob);
        service.onRemove(event);
        assertFalse(service.leads(mob));
    }

    @Test
    void reloadTakesThoseAlreadyInTheWorld() {
        service.reload();
        pass(1);
        assertTrue(service.leads(mob));
    }

}
