package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.attack.AttackDefinition;
import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpellActionTest {

    private record Cast(String id, double x, boolean fromAim, double power, Predicate<Player> victims,
            BiConsumer<Player, Double> damage) {
    }

    private final Set<String> known = new HashSet<>(Set.of("rift"));
    private final List<Cast> casts = new ArrayList<>();
    private final SpellAction.Spells magic = new SpellAction.Spells() {
        @Override
        public boolean has(String id) {
            return known.contains(id);
        }

        @Override
        public SpellAction.Reach reach(String id) {
            return SpellAction.Reach.NONE;
        }

        @Override
        public void cast(String id, LivingEntity caster, Location aim, boolean fromAim, double power,
                Predicate<Player> victims, BiConsumer<Player, Double> damage) {
            casts.add(new Cast(id, aim.getX(), fromAim, power, victims, damage));
        }
    };
    private final World world = mock(World.class);
    private final Husk boss = mock(Husk.class);
    private final Player ana = player(5);
    private Collection<Player> arena;
    private SpellAction.Spells current = magic;
    private final ActionRegistry actions = new ActionRegistry(mock(Plugin.class));

    SpellActionTest() {
        when(boss.getWorld()).thenReturn(world);
        SpellAction.register(actions, () -> current, mob -> arena);
    }

    private Player player(double x) {
        Player player = mock(Player.class);
        when(player.isValid()).thenReturn(true);
        when(player.getWorld()).thenReturn(world);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, 64, 0));
        when(player.getHeight()).thenReturn(1.8);
        return player;
    }

    private void run(LivingEntity target, List<Location> marks, String... params) {
        Map<String, String> map = params.length == 0 ? Map.of("spell", "rift")
                : Map.of("spell", "rift", params[0], params[1]);
        actions.executeAll(List.of(new MobAction("CAST_SPELL", map)), new MobActionContext(boss, null, target, marks));
    }

    private Location mark(double x) {
        return new Location(world, x, 64, 0);
    }

    @Test
    void castsOncePerMark() {
        run(ana, List.of(mark(1), mark(2)), "from", "at");
        assertEquals(List.of(1.0, 2.0), casts.stream().map(Cast::x).toList());
        assertTrue(casts.stream().allMatch(cast -> cast.fromAim() && cast.power() == 1));
    }

    @Test
    void withoutMarksItAimsAtTheTarget() {
        run(ana, List.of(), "power", "1.5");
        assertEquals(5, casts.getFirst().x());
        assertFalse(casts.getFirst().fromAim());
        assertEquals(1.5, casts.getFirst().power());
    }

    @Test
    void withoutTargetNothingHappens() {
        run(null, List.of());
        current = SpellAction.Spells.NONE;
        run(ana, List.of(mark(1)));
        assertEquals(List.of(), casts);
    }

    @Test
    void aTargetGoneMidWarningIsHarmless() {
        run(null, List.of(mark(3)));
        assertEquals(3, casts.getFirst().x());
    }

    @Test
    void onlyWhoFightsInTheArena() {
        Player outside = player(8);
        Player creative = player(2);
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);
        run(ana, List.of(mark(1)));
        Predicate<Player> victims = casts.getFirst().victims();
        assertTrue(victims.test(ana) && victims.test(outside), "sin arena, quien pelee");
        assertFalse(victims.test(creative));

        arena = List.of(ana, creative);
        assertTrue(victims.test(ana), "se pregunta en cada golpe");
        assertFalse(victims.test(outside));
        assertFalse(victims.test(creative));
    }

    @Test
    void damageCountsAsAnAbility() {
        List<Boolean> scripted = new ArrayList<>();
        doAnswer(call -> scripted.add(ScriptedDamage.active())).when(ana).damage(anyDouble(), any(Entity.class));
        run(ana, List.of(mark(1)));
        casts.getFirst().damage().accept(ana, 7.0);
        assertEquals(List.of(true), scripted);
    }

    @Test
    void usableFollowsMagic() {
        AttackDefinition spell = attack(new MobAction("CAST_SPELL", Map.of("spell", "rift")));
        AttackDefinition plain = attack(new MobAction("DAMAGE", Map.of()));
        Predicate<AttackDefinition> usable = SpellAction.usable(() -> current);
        assertTrue(usable.test(spell) && usable.test(plain));
        known.clear();
        assertFalse(usable.test(spell));
        assertTrue(usable.test(plain));
        known.add("rift");
        assertTrue(usable.test(spell));
        current = SpellAction.Spells.NONE;
        assertFalse(usable.test(spell));
    }

    private static AttackDefinition attack(MobAction end) {
        return new AttackDefinition("a", 1, 0, 0, 16, Shape.LINE, false, 4, 2, 90, 2, 8, 24, "?", null, null, List.of(),
                List.of(), List.of(end));
    }

}
