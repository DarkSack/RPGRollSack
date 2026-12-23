package com.sack.rpgroll.mobs.overhaul.action;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.rarity.MobRarities;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.BuiltinMobActions;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Los que llama una habilidad: de su misma especie, contados, sin premio y por un rato. */
class MinionsTest {

    private final Plugin plugin = mock(Plugin.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final World world = mock(World.class);
    private final ActionRegistry registry = new ActionRegistry(plugin);
    private final Minions minions = new Minions(plugin);
    private final FakeMob<Husk> summoner = husk();
    private final List<FakeMob<Husk>> born = new ArrayList<>();

    private FakeMob<Husk> husk() {
        return new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 20.0));
    }

    @BeforeEach
    void setUp() {
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getName()).thenReturn("RPGRoll-Mobs");
        when(plugin.namespace()).thenReturn("rpgroll-mobs");
        when(server.getScheduler()).thenReturn(scheduler);
        BuiltinMobActions.registerAll(registry, plugin, minions);
        when(world.spawnEntity(any(), eq(EntityType.HUSK), eq(SpawnReason.CUSTOM), any())).thenAnswer(call -> {
            FakeMob<Husk> minion = husk();
            call.<Consumer<Entity>>getArgument(3).accept(minion.entity);
            born.add(minion);
            return minion.entity;
        });
    }

    private void summon(Map<String, String> params) {
        registry.executeAll(List.of(new MobAction("SUMMON", params)), new MobActionContext(summoner.entity, null, null));
    }

    private void removed(Entity entity) {
        EntityRemoveFromWorldEvent event = mock(EntityRemoveFromWorldEvent.class);
        when(event.getEntity()).thenReturn(entity);
        minions.onRemove(event);
    }

    private boolean hurts(Entity from, Entity victim) {
        var event = mock(org.bukkit.event.entity.EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(from);
        when(event.getEntity()).thenReturn(victim);
        minions.onHurt(event);
        return !org.mockito.Mockito.mockingDetails(event).getInvocations().stream()
                .anyMatch(call -> call.getMethod().getName().equals("setCancelled"));
    }

    /** Las flechas perdidas de la guardia daban a su rey, y acababan peleando entre ellos. */
    @Test
    void theyDoNotHurtTheirOwn() {
        summon(Map.of("entity", "HUSK", "amount", "2", "minions", "true"));
        Entity guard = born.getFirst().entity;
        var arrow = mock(org.bukkit.entity.Arrow.class);
        when(arrow.getShooter()).thenReturn(born.getFirst().entity);
        assertFalse(hurts(arrow, summoner.entity));
        assertFalse(hurts(guard, born.getLast().entity));
        assertFalse(hurts(summoner.entity, guard));
        assertTrue(hurts(guard, husk().entity));
        assertTrue(hurts(husk().entity, guard));
    }

    @Test
    void selfIsItsOwnKind() {
        summon(Map.of("entity", "SELF", "amount", "2", "minions", "true"));
        assertEquals(2, born.size());
        assertTrue(Minions.is(born.getFirst().entity));
        verify(born.getFirst().entity).setPersistent(false);
        assertFalse(Minions.is(summoner.entity));
    }

    @Test
    void selfWorksWithoutMinions() {
        summon(Map.of("entity", "SELF"));
        verify(world).spawnEntity(any(Location.class), eq(EntityType.HUSK));
        assertTrue(born.isEmpty());
    }

    @Test
    void summonsRunOut() {
        for (int i = 0; i < 5; i++) {
            summon(Map.of("entity", "SELF", "minions", "true", "max-uses", "2"));
        }
        assertEquals(2, born.size());
    }

    /** Para que una habilidad sepa si le toca la primera llamada o la segunda. */
    @Test
    void conditionsKnowHowManyTimesItCalled() {
        com.sack.rpgroll.mobs.condition.MobConditionEvaluator evaluator =
                new com.sack.rpgroll.mobs.condition.MobConditionEvaluator(
                        new com.sack.rpgroll.mobs.registry.ConditionRegistry());
        com.sack.rpgroll.mobs.condition.MobConditionContext context =
                new com.sack.rpgroll.mobs.condition.MobConditionContext(summoner.entity, null);
        assertTrue(evaluator.evaluateAll(java.util.List.of("mob.summons == 0"), context));
        summon(Map.of("entity", "SELF", "minions", "true", "max-uses", "2"));
        assertTrue(evaluator.evaluateAll(java.util.List.of("mob.summons == 1"), context));
    }

    /** Si no, llamarían a otros que llamarían a otros. */
    @Test
    void aMinionDoesNotSummon() {
        summoner.data.put(FakeMob.key("minion"), true);
        summon(Map.of("entity", "SELF", "minions", "true"));
        assertTrue(born.isEmpty());
    }

    @Test
    void minionsGiveNothing() {
        summon(Map.of("entity", "SELF", "minions", "true"));
        List<ItemStack> drops = new ArrayList<>(List.of(mock(ItemStack.class)));
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(born.getFirst().entity);
        when(event.getDrops()).thenReturn(drops);
        minions.onDeath(event);
        assertTrue(drops.isEmpty());
        verify(event).setDroppedExp(0);

        EntityDeathEvent other = mock(EntityDeathEvent.class);
        when(other.getEntity()).thenReturn(summoner.entity);
        minions.onDeath(other);
        verify(other, never()).setDroppedExp(anyInt());
    }

    @Test
    void minionsHaveNoRarity() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            MobRarities rarities = new MobRarities(plugin, mock(LangManager.class), mob -> false);
            assertTrue(rarities.eligible(summoner.entity, SpawnReason.CUSTOM));
            summoner.data.put(FakeMob.key("minion"), true);
            assertFalse(rarities.eligible(summoner.entity, SpawnReason.CUSTOM));
        }
    }

    /** Apagando el servidor no se pueden programar tareas: se van en el acto. */
    @Test
    void minionsLeaveAtOnceWhenShuttingDown() {
        summon(Map.of("entity", "SELF", "minions", "true", "amount", "1"));
        removed(summoner.entity);
        verify(scheduler, never()).runTask(any(Plugin.class), any(Runnable.class));
        verify(born.getFirst().entity).remove();
    }

    @Test
    void minionsLeaveWithTheirSummoner() {
        when(plugin.isEnabled()).thenReturn(true);
        summon(Map.of("entity", "SELF", "minions", "true", "amount", "2"));
        removed(born.getFirst().entity);
        removed(summoner.entity);
        ArgumentCaptor<Runnable> next = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(eq(plugin), next.capture());
        next.getValue().run();
        verify(born.get(1).entity).remove();
    }

    @Test
    void minionsLeaveWithTime() {
        summon(Map.of("entity", "SELF", "minions", "true", "seconds", "12"));
        ArgumentCaptor<Runnable> later = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(eq(plugin), later.capture(), eq(240L));
        later.getValue().run();
        verify(born.getFirst().entity).remove();
        removed(summoner.entity);
        verify(scheduler, never()).runTask(any(Plugin.class), any(Runnable.class));
        verify(scheduler, never()).runTaskTimer(any(Plugin.class), any(Runnable.class), anyLong(), anyLong());
    }

}
