package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.magic.api.CreatureCast;
import com.sack.rpgroll.magic.core.RuneManager;
import com.sack.rpgroll.magic.core.SchoolManager;
import com.sack.rpgroll.magic.core.SpellComponent;
import com.sack.rpgroll.magic.core.SpellComponentType;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Event;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.sack.rpgroll.magic.engine.CastWorld.component;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Una criatura lanza: solo alcanza a quien se le permite y no toca nada más. */
class CreatureCastTest {

    private static final int TICKS = 200;

    private final CastWorld world = new CastWorld();
    private final Husk boss = world.add(Husk.class, 0, 0);
    private final List<Event> events = new ArrayList<>();
    private final SchoolManager schools = mock(SchoolManager.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private final Set<Player> allowed = new HashSet<>();
    private final List<String> hits = new ArrayList<>();
    private final SpellCastEngine engine;
    /** Tareas del programador: la próxima vez que tocan y cada cuánto se repiten (0: una vez). */
    private final List<Task> tasks = new ArrayList<>();
    private long now;
    private MockedStatic<Bukkit> bukkit;

    private static final class Task {
        Runnable run;
        long at;
        long every;
        boolean cancelled;
    }

    CreatureCastTest() {
        when(schools.get("fuego")).thenReturn(Optional.of(CastWorld.school()));
        LangManager lang = mock(LangManager.class,
                call -> call.getMethod().getReturnType() == String.class ? "razón" : null);
        engine = new SpellCastEngine(mock(Plugin.class, org.mockito.Mockito.RETURNS_DEEP_STUBS), schools,
                mock(RuneManager.class), lang, events::add);
    }

    @BeforeEach
    void open() {
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskLater(any(Plugin.class), any(Runnable.class), anyLong()))
                .thenAnswer(call -> schedule(call.getArgument(1), call.getArgument(2), 0));
        when(scheduler.runTaskTimer(any(Plugin.class), any(Runnable.class), anyLong(), anyLong()))
                .thenAnswer(call -> schedule(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
        org.mockito.Mockito.doAnswer(call -> {
            tasks.get(call.<Integer>getArgument(0)).cancelled = true;
            return null;
        }).when(scheduler).cancelTask(anyInt());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    private BukkitTask schedule(Runnable run, long delay, long every) {
        Task task = new Task();
        task.run = run;
        task.at = now + Math.max(1, delay);
        task.every = every;
        tasks.add(task);
        BukkitTask handle = mock(BukkitTask.class);
        when(handle.getTaskId()).thenReturn(tasks.size() - 1);
        return handle;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            now++;
            for (Task task : List.copyOf(tasks)) {
                if (!task.cancelled && task.at <= now) {
                    task.at = now + task.every;
                    task.cancelled = task.every == 0;
                    task.run.run();
                }
            }
        }
    }

    private Player player(double x, double z, boolean allow) {
        Player player = world.add(Player.class, x, z);
        when(player.getName()).thenReturn("j" + world.entities.size());
        if (allow) {
            allowed.add(player);
        }
        return player;
    }

    private CreatureCast at(double x, double z, boolean fromAim, double power) {
        return new CreatureCast(boss, new Location(world.world, x, 64, z), fromAim, power, allowed::contains,
                (player, amount) -> hits.add(player.getName() + " " + amount));
    }

    private CastResult cast(CreatureCast cast, SpellComponent... components) {
        return engine.castAs(CastWorld.spell(components), cast);
    }

    private void ahead(SpellComponent... components) {
        assertTrue(cast(at(0, 10, false, 1), components).success());
        ticks(TICKS);
    }

    private static void untouched(LivingEntity who) {
        verify(who, never()).damage(anyDouble(), any(Entity.class));
        verify(who, never()).damage(anyDouble());
    }

    @Test
    void onlyHurtsAllowedPlayers() {
        Player victim = player(2, 0, true);
        Player stranger = player(-2, 0, false);
        Villager villager = world.add(Villager.class, 0, 2);
        Zombie minion = world.add(Zombie.class, 0, -2);

        ahead(component(SpellComponentType.DAMAGE_AREA, "radius", "4", "amount", "5"));

        assertEquals(List.of(victim.getName() + " 5.0"), hits);
        List.of(victim, stranger, villager, minion, boss).forEach(CreatureCastTest::untouched);
    }

    @Test
    void projectileGoesThroughTheRest() {
        world.add(Villager.class, 0, 4);
        player(0, 6, false);
        Player victim = player(0, 9, true);

        ahead(component(SpellComponentType.PROJECTILE, "speed", "1", "max-distance", "15"),
                component(SpellComponentType.DAMAGE_DIRECT, "amount", "16"));

        assertEquals(List.of(victim.getName() + " 16.0"), hits);
    }

    @Test
    void pierceFromYaml() {
        Player first = player(0, 4, true);
        Player second = player(0, 8, true);
        SpellComponent damage = component(SpellComponentType.DAMAGE_DIRECT, "amount", "9");

        ahead(component(SpellComponentType.PROJECTILE, "speed", "1", "max-distance", "12"), damage);
        assertEquals(List.of(first.getName() + " 9.0"), hits);

        hits.clear();
        ahead(component(SpellComponentType.PROJECTILE, "speed", "1", "max-distance", "12", "pierce", "8"), damage);
        assertEquals(List.of(first.getName() + " 9.0", second.getName() + " 9.0"), hits);
    }

    /** Quien se apartó del proyectil no lo recibe después por la mirada del lanzador. */
    @Test
    void aMissedProjectileHurtsNobody() {
        Player away = player(0, 5, true);
        when(world.world.rayTraceEntities(any(), any(), anyDouble(), anyDouble(), any())).thenReturn(
                new org.bukkit.util.RayTraceResult(new org.bukkit.util.Vector(0, 64, 5), away));
        Material wall = mock(Material.class);
        when(wall.isSolid()).thenReturn(true);
        when(world.block.getType()).thenReturn(wall);

        ahead(component(SpellComponentType.PROJECTILE), component(SpellComponentType.DAMAGE_DIRECT, "amount", "16"));

        assertEquals(List.of(), hits);
    }

    @Test
    void aimIsFixed() {
        Player victim = player(0, 8, true);
        player(8, 0, true);
        cast(at(0, 10, false, 1), component(SpellComponentType.DELAY, "ticks", "5"),
                component(SpellComponentType.DAMAGE_LINE, "range", "10", "width", "1", "amount", "5"),
                component(SpellComponentType.DAMAGE_CONE, "range", "10", "angle-degrees", "40", "amount", "7"));
        world.look(boss, 0, 0, -90);
        ticks(10);
        assertEquals(List.of(victim.getName() + " 5.0", victim.getName() + " 7.0"), hits);
    }

    @Test
    void fromAimStartsAtTheMark() {
        player(1, 0, true);
        Player marked = player(0, 12, true);
        cast(at(0, 12, true, 1), component(SpellComponentType.DAMAGE_AREA, "radius", "3", "amount", "5"));
        assertEquals(List.of(marked.getName() + " 5.0"), hits);
    }

    @Test
    void noNaNWhenAimIsTheCaster() {
        Player victim = player(0, 5, true);
        cast(at(0, 0, false, 1), component(SpellComponentType.DAMAGE_LINE, "range", "10", "amount", "5"));
        assertEquals(List.of(victim.getName() + " 5.0"), hits, "sin dirección, hacia donde mira");
    }

    @Test
    void powerMultipliesDamageAndHeal() {
        Player victim = player(0, 2, true);
        cast(at(0, 10, false, 1.5), component(SpellComponentType.DAMAGE_AREA, "amount", "10"),
                component(SpellComponentType.HEAL, "amount", "4"));
        assertEquals(List.of(victim.getName() + " 15.0"), hits);
        verify(boss).heal(6);
    }

    @ParameterizedTest
    @EnumSource(names = {"BREAK_BLOCK", "PLACE_BLOCK", "FREEZE_WATER", "COMMAND", "SUMMON", "MESSAGE"})
    void touchesNothing(SpellComponentType type) {
        when(world.block.getType()).thenReturn(type == SpellComponentType.FREEZE_WATER ? Material.WATER : Material.STONE);
        ahead(component(type, "command", "say hola", "text", "hola", "material", "STONE", "entity", "WOLF"));
        verify(world.block, never()).setType(any());
        verify(world.block, never()).setType(any(), anyBoolean());
        verify(world.block, never()).breakNaturally();
        verify(world.world, never()).spawnEntity(any(), any());
        verifyNoInteractions(plugins);
        bukkit.verify(() -> Bukkit.dispatchCommand(any(), anyString()), never());
    }

    @Test
    void igniteBurnsTargetsNotTheGround() {
        Player victim = player(0, 2, true);
        ahead(component(SpellComponentType.IGNITE, "fire-ticks", "60"));
        verifyNoInteractions(plugins);
        ahead(component(SpellComponentType.DAMAGE_AREA), component(SpellComponentType.IGNITE, "fire-ticks", "60"));
        verify(victim).setFireTicks(60);
        verifyNoInteractions(plugins);
    }

    @Test
    void diesWithTheCaster() {
        player(0, 9, true);
        cast(at(0, 10, false, 1), component(SpellComponentType.PROJECTILE, "speed", "1"),
                component(SpellComponentType.DAMAGE_DIRECT));
        cast(at(0, 9, true, 1), component(SpellComponentType.DELAY, "ticks", "10"),
                component(SpellComponentType.DAMAGE_AREA));
        ticks(3);
        when(boss.isDead()).thenReturn(true);
        ticks(TICKS);
        assertEquals(List.of(), hits);
        assertTrue(tasks.stream().allMatch(task -> task.cancelled), "no queda nada en marcha");
    }

    @Test
    void movesOnlyItself() {
        Player victim = player(0, 3, true);
        cast(at(0, 10, false, 1), component(SpellComponentType.LEAP, "forward", "2", "up", "0.5"));
        ArgumentCaptor<org.bukkit.util.Vector> jump = ArgumentCaptor.forClass(org.bukkit.util.Vector.class);
        verify(boss).setVelocity(jump.capture());
        assertEquals(2, jump.getValue().getZ(), 1e-6);
        assertEquals(0.5, jump.getValue().getY(), 1e-6);
        verify(victim, never()).setVelocity(any());
    }

    @Test
    void noEvent() {
        ahead(component(SpellComponentType.DAMAGE_AREA));
        assertEquals(List.of(), events);
    }

    @Test
    void missingSchoolFails() {
        when(schools.get("fuego")).thenReturn(Optional.empty());
        assertFalse(cast(at(0, 10, false, 1)).success());
    }

}
