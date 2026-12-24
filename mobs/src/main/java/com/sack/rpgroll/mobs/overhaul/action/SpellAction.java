package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.attack.AttackDefinition;
import com.sack.rpgroll.mobs.attack.AttackRunner;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * {@code CAST_SPELL}: la criatura lanza un hechizo de RPGRoll-Magic. En un ataque va a lo que se marcó; en una habilidad, a
 * donde está su objetivo en ese instante.
 */
public final class SpellAction {

    public static final String TYPE = "CAST_SPELL";

    /** Lo que hace falta de Magic. */
    public interface Spells {

        /** No está Magic, o es anterior a la 1.1.14. */
        Spells NONE = new Spells() {
            @Override
            public boolean has(String id) {
                return false;
            }

            @Override
            public Reach reach(String id) {
                return Reach.NONE;
            }

            @Override
            public void cast(String id, LivingEntity caster, Location aim, boolean fromAim, double power,
                    Predicate<Player> victims, BiConsumer<Player, Double> damage) {
            }
        };

        boolean has(String id);

        Reach reach(String id);

        void cast(String id, LivingEntity caster, Location aim, boolean fromAim, double power,
                Predicate<Player> victims, BiConsumer<Player, Double> damage);
    }

    /**
     * Para el validador.
     *
     * @param radius  su mayor área; 0, no tiene
     * @param width   radio de su proyectil o de su línea; 0, no tiene
     * @param ignored lo que no hará en manos de una criatura
     */
    public record Reach(double radius, double width, Set<String> ignored) {
        public static final Reach NONE = new Reach(0, 0, Set.of());
    }

    private SpellAction() {
    }

    /** @param arena los que pelean con esa criatura en un altar, o {@code null} si no está en uno */
    public static void register(ActionRegistry registry, Supplier<Spells> magic,
            Function<LivingEntity, Collection<Player>> arena) {

        registry.register(TYPE, (action, ctx) -> {
            String id = spell(action);
            Spells spells = magic.get();
            if (!spells.has(id)) {
                return;
            }
            LivingEntity mob = ctx.mob();
            LivingEntity target = ctx.target();
            List<Location> marks = !ctx.marks().isEmpty() ? ctx.marks() : target == null ? List.of()
                    : List.of(target.getLocation().add(0, target.getHeight() / 2, 0));
            boolean fromAim = action.param("from", "SELF").trim().equalsIgnoreCase("AT");
            double power = Double.parseDouble(action.param("power", "1"));
            for (Location mark : marks) {
                if (!mob.getWorld().equals(mark.getWorld())) {
                    continue;
                }
                spells.cast(id, mob, mark, fromAim, power, player -> {
                    Collection<Player> fighters = arena.apply(mob);
                    return AttackRunner.fights(player) && (fighters == null || fighters.contains(player));
                }, (player, amount) -> ScriptedDamage.run(() -> player.damage(amount, mob)));
            }
        });
    }

    /** Falso si a ese ataque le falta alguno de sus hechizos. */
    public static Predicate<AttackDefinition> usable(Supplier<Spells> magic) {
        return attack -> spells(attack).allMatch(id -> magic.get().has(id));
    }

    /** Los hechizos que lanza ese ataque. */
    public static Stream<String> spells(AttackDefinition attack) {
        return Stream.of(attack.start(), attack.hit(), attack.end()).flatMap(List::stream)
                .filter(action -> action.type().equals(TYPE)).map(SpellAction::spell);
    }

    private static String spell(MobAction action) {
        return action.param("spell", "").trim();
    }

}
