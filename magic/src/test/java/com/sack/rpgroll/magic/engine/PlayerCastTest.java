package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.common.stat.StatSource;
import com.sack.rpgroll.common.stat.Stats;
import com.sack.rpgroll.magic.core.SpellComponentType;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static com.sack.rpgroll.magic.engine.CastWorld.component;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lo que hace cada componente en manos de un jugador. Si esto cambia, cambian los hechizos de los servidores. */
class PlayerCastTest {

    private final CastWorld world = new CastWorld();
    private final Player caster = world.add(Player.class, 0, 0);
    private final SpellCastContext context = world.cast(caster);
    private final SpellComponentExecutor executor = new SpellComponentExecutor(mock(Plugin.class,
            org.mockito.Mockito.RETURNS_DEEP_STUBS));

    private void run(SpellComponentType type, String... params) {
        executor.execute(component(type, params), context);
    }

    private void hurt(LivingEntity who, double amount) {
        verify(who).damage(amount, caster);
    }

    private static void safe(LivingEntity who) {
        verify(who, never()).damage(anyDouble(), any(org.bukkit.entity.Entity.class));
    }

    private Vector push(LivingEntity who) {
        ArgumentCaptor<Vector> velocity = ArgumentCaptor.forClass(Vector.class);
        verify(who).setVelocity(velocity.capture());
        return velocity.getValue();
    }

    @Test
    void areaHurtsEveryLivingButTheCaster() {
        Player other = world.add(Player.class, 2, 0);
        Zombie zombie = world.add(Zombie.class, -2, 0);
        Villager villager = world.add(Villager.class, 0, 3);
        Zombie far = world.add(Zombie.class, 20, 0);

        run(SpellComponentType.DAMAGE_AREA, "radius", "4", "amount", "5");

        hurt(other, 5);
        hurt(zombie, 5);
        hurt(villager, 5);
        safe(far);
        safe(caster);
        assertEquals(List.of(other, zombie, villager), context.currentTargets());
    }

    @Test
    void lineFollowsTheEyes() {
        Zombie ahead = world.add(Zombie.class, 0, 6);
        Zombie behind = world.add(Zombie.class, 0, -6);
        Zombie aside = world.add(Zombie.class, 3, 6);

        run(SpellComponentType.DAMAGE_LINE, "range", "10", "width", "1", "amount", "5");

        hurt(ahead, 5);
        safe(behind);
        safe(aside);
    }

    @Test
    void coneFollowsTheEyes() {
        Zombie ahead = world.add(Zombie.class, 1, 5);
        Zombie behind = world.add(Zombie.class, 0, -5);
        Zombie aside = world.add(Zombie.class, 5, 1);

        run(SpellComponentType.DAMAGE_CONE, "range", "6", "angle-degrees", "60", "amount", "5");

        hurt(ahead, 5);
        safe(behind);
        safe(aside);
    }

    @Test
    void chainJumpsToTheNearest() {
        Zombie first = world.add(Zombie.class, 0, 3);
        Zombie second = world.add(Zombie.class, 0, 6);
        Zombie third = world.add(Zombie.class, 0, 9);

        run(SpellComponentType.DAMAGE_CHAIN, "max-jumps", "2", "radius", "4", "amount", "5");

        assertEquals(List.of(first, second), context.currentTargets());
        safe(third);
    }

    @Test
    void directUsesTheTargets() {
        Zombie hit = world.add(Zombie.class, 0, 3);
        Zombie near = world.add(Zombie.class, 0, 4);
        context.setCurrentTargets(List.of(hit));

        run(SpellComponentType.DAMAGE_DIRECT, "amount", "8");

        hurt(hit, 8);
        safe(near);
    }

    @Test
    void pushFollowsTheLookAndPullComesBack() {
        Zombie pushed = world.add(Zombie.class, 5, 0);
        context.setCurrentTargets(List.of(pushed));
        run(SpellComponentType.PUSH, "strength", "2");
        Vector away = push(pushed);
        assertEquals(0, away.getX(), 1e-6);
        assertEquals(2, away.getZ(), 1e-6);
        assertEquals(0.3, away.getY(), 1e-6);

        Zombie pulled = world.add(Zombie.class, 5, 0);
        context.setCurrentTargets(List.of(pulled));
        run(SpellComponentType.PULL, "strength", "2");
        Vector back = push(pulled);
        assertEquals(-2, back.getX(), 1e-6);
        assertEquals(0.2, back.getY(), 1e-6);
    }

    @Test
    void healGoesToTheCasterOrTheTarget() {
        Zombie ally = world.add(Zombie.class, 0, 3);
        context.setCurrentTargets(List.of(ally));

        run(SpellComponentType.HEAL, "amount", "5");
        run(SpellComponentType.HEAL, "amount", "6", "target", "target");

        verify(caster).heal(5);
        verify(ally).heal(6);
    }

    @Test
    void resistanceTakesUpToEightyPercent() {
        Player tough = world.add(Player.class, 0, 3);
        Player normal = world.add(Player.class, 0, 4);
        StatSource source = (player, stat) -> player == tough && stat.equals(Stats.MAGIC_RESISTANCE) ? 95 : 0;
        ServicesManager services = mock(ServicesManager.class);
        when(services.getRegistrations(StatSource.class)).thenReturn(List.of(new RegisteredServiceProvider<>(
                StatSource.class, source, org.bukkit.plugin.ServicePriority.Normal, mock(Plugin.class))));
        context.setCurrentTargets(List.of(tough, normal));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServer).thenReturn(mock(Server.class));
            bukkit.when(Bukkit::getServicesManager).thenReturn(services);
            run(SpellComponentType.DAMAGE_DIRECT, "amount", "10");
        }

        ArgumentCaptor<Double> amount = ArgumentCaptor.forClass(Double.class);
        verify(tough).damage(amount.capture(), eq(caster));
        assertEquals(2, amount.getValue(), 1e-9);
        hurt(normal, 10);
    }

    @Test
    void breakBlockGoesThroughThePlayer() {
        when(world.block.getType()).thenReturn(Material.STONE);
        run(SpellComponentType.BREAK_BLOCK);
        verify(caster).breakBlock(world.block);
    }

    @Test
    void igniteBurnsTheTargets() {
        Zombie target = world.add(Zombie.class, 0, 3);
        context.setCurrentTargets(List.of(target));
        run(SpellComponentType.IGNITE, "fire-ticks", "60");
        verify(target).setFireTicks(60);
    }

    @Test
    void igniteWithoutTargetsAsksForTheBlock() {
        PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> {
            ((BlockIgniteEvent) call.getArgument(0)).setCancelled(true);
            return null;
        }).when(plugins).callEvent(any(BlockIgniteEvent.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            run(SpellComponentType.IGNITE);
        }

        ArgumentCaptor<BlockIgniteEvent> asked = ArgumentCaptor.forClass(BlockIgniteEvent.class);
        verify(plugins).callEvent(asked.capture());
        assertEquals(caster, asked.getValue().getPlayer());
        verify(world.block, never()).setType(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void commandRunsInTheConsole() {
        when(caster.getName()).thenReturn("Ana");
        ConsoleCommandSender console = mock(ConsoleCommandSender.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getConsoleSender).thenReturn(console);
            run(SpellComponentType.COMMAND, "command", "say %caster% %target%");
            bukkit.verify(() -> Bukkit.dispatchCommand(console, "say Ana Ana"));
        }
    }

    @Test
    void summonSpawns() {
        run(SpellComponentType.SUMMON, "entity", "WOLF");
        verify(world.world).spawnEntity(any(), eq(EntityType.WOLF));
    }

    @Test
    void messageReachesTheCaster() {
        run(SpellComponentType.MESSAGE, "text", "hola");
        ArgumentCaptor<Component> text = ArgumentCaptor.forClass(Component.class);
        verify(caster).sendMessage(text.capture());
        assertTrue(text.getValue().toString().contains("hola"));
    }

}
