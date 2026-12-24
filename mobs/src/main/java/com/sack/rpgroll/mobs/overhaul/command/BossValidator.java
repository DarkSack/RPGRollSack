package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.attack.AttackDefinition;
import com.sack.rpgroll.mobs.attack.Moment;
import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.attack.AttackDefinition.Where;
import com.sack.rpgroll.mobs.attack.AttackParser;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.encounter.EncounterDefinition;
import com.sack.rpgroll.mobs.overhaul.action.OverhaulActions;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Reach;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Spells;
import com.sack.rpgroll.mobs.parts.PartDefinition;
import com.sack.rpgroll.mobs.parts.PartsParser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Lo que está mal en los ataques de un jefe y en los altares, para {@code /mobadmin overhaul validate}. */
public final class BossValidator {

    /** Con este alcance, un ataque bajo el objetivo llega a quien se suba a una torre. */
    private static final double TOWER = 12;

    /** Lo que sabe el servidor. {@code animations}: las de un modelo, o {@code null} si no está. */
    public record Known(Set<String> actions, Function<String, Set<String>> animations, Predicate<String> biome,
            Predicate<String> block, Predicate<String> item, Set<String> regions, Spells spells) {
    }

    private BossValidator() {
    }

    public static List<String> validate(Collection<MobDefinition> mobs, Collection<EncounterDefinition> altars,
            Known known) {

        List<String> problems = new ArrayList<>();
        for (MobDefinition mob : mobs) {
            attacks("jefe " + mob.id() + ": ", mob, known, problems);
            body("jefe " + mob.id() + ": ", mob, problems);
        }
        for (EncounterDefinition altar : altars) {
            altar("altar " + altar.id() + ": ", altar, mobs, altars, known, problems);
        }
        return problems;
    }

    private static void attacks(String at, MobDefinition mob, Known known, List<String> problems) {

        Set<String> ids = mob.attacks().list().stream().map(AttackDefinition::id).collect(Collectors.toSet());
        for (MobPhase phase : mob.phases()) {
            phase.attackWeights().keySet().stream().filter(id -> !ids.contains(id)).forEach(id -> problems.add(
                    at + "la fase '" + phase.id() + "' cambia el ataque '" + id + "', que no existe"));
        }
        for (AttackDefinition attack : mob.attacks().list()) {
            String name = at + "el ataque '" + attack.id() + "' ";
            attack.when().keySet().stream().filter(fact -> !Moment.known().contains(fact)).forEach(fact -> problems.add(
                    name + "tiene en 'when' la situación '" + fact + "', que no existe; hay " + Moment.known()));
            if (attack.then() != null && !ids.contains(attack.then())) {
                problems.add(name + "encadena con '" + attack.then() + "', que no existe");
            }
            List<MobAction> actions = Stream.of(attack.start(), attack.hit(), attack.end()).flatMap(List::stream).toList();
            if (actions.isEmpty()) {
                problems.add(name + "no hace nada: no tiene start, hit ni end");
            }
            actions.stream().filter(action -> !known.actions().contains(action.type())).forEach(action -> problems.add(
                    name + "usa la acción desconocida " + action.type()));
            spells(name, attack, known.spells(), problems);
            if (OverhaulActions.particle(attack.particle()) == null) {
                problems.add(name + "no se verá: la partícula " + attack.particle() + " no existe o necesita datos");
            }
            if (attack.animation() != null) {
                models(mob).filter(model -> lacks(known.animations().apply(model), attack.animation())).forEach(model ->
                        problems.add(name + "pide la animación '" + attack.animation() + "', que su modelo " + model
                                + " no tiene"));
            }
            if (attack.shape() == Shape.SAFE && attack.size() < 1.5) {
                problems.add(name + "deja refugios de " + attack.size() + " bloques: con menos de 1.5 no se cabe");
            }
            actions.stream().filter(action -> action.type().equals("BURROW")
                    && AttackParser.millis(action.param("duration", ""), 0) > 5000).forEach(action -> problems.add(
                            name + "se hunde más de 5 s: saldrá a los 5"));
        }
    }

    private static Stream<String> models(MobDefinition mob) {
        return Stream.concat(Stream.of(mob.model()).map(MobModel::modelEngineId),
                mob.phases().stream().map(MobPhase::model)).filter(Objects::nonNull);
    }

    private static boolean lacks(Set<String> animations, String animation) {
        return animations != null && !animations.contains(animation);
    }

    /** Lo que vuela o va por partes. */
    private static void body(String at, MobDefinition mob, List<String> problems) {

        if (mob.flight() != null && mob.attacks().list().stream().allMatch(a -> a.stage() == Where.GROUND)) {
            problems.add(at + "vuela, pero ningún ataque suyo dice while: AIR ni ANY: arriba no hará nada");
        }
        mob.parts().stream().filter(part -> part.model() == null).forEach(part -> problems.add(
                at + "la parte '" + part.id() + "' no tiene model: se verá un husk"));
        int count = mob.parts().stream().mapToInt(PartDefinition::count).sum();
        if (count > PartsParser.MOST) {
            problems.add(at + "tiene " + count + " partes: solo se pondrán " + PartsParser.MOST);
        }
        Set<String> parts = mob.parts().stream().map(PartDefinition::id).collect(Collectors.toSet());
        for (MobPhase phase : mob.phases()) {
            phase.dropParts().stream().filter(id -> !parts.contains(id)).forEach(id -> problems.add(
                    at + "la fase '" + phase.id() + "' quita la parte '" + id + "', que no existe"));
        }
    }

    private static void spells(String name, AttackDefinition attack, Spells magic, List<String> problems) {

        if (magic == Spells.NONE) {
            return;
        }
        SpellAction.spells(attack).forEach(id -> {
            if (!magic.has(id)) {
                problems.add(name + "lanza el hechizo '" + id + "', que no existe en RPGRoll-Magic");
                return;
            }
            Reach reach = magic.reach(id);
            boolean line = attack.shape() == Shape.LINE;
            double spell = line ? reach.width() : reach.radius();
            double mark = line ? attack.width() / 2 : attack.size();
            if (spell > mark) {
                problems.add(name + "lanza '" + id + "', que alcanza " + spell + " y su marca " + mark
                        + ": dará a quien se apartó");
            }
            if (!reach.ignored().isEmpty()) {
                problems.add(name + "lanza '" + id + "', y una criatura no hará " + String.join(", ",
                        new TreeSet<>(reach.ignored())));
            }
            if (attack.hit().stream().anyMatch(action -> action.type().equals("DAMAGE"))) {
                problems.add(name + "lanza '" + id + "' y tiene DAMAGE en hit: solo contará uno de los dos golpes");
            }
        });
    }

    /** Cuántos ataques esperan a que se instale o actualice RPGRoll-Magic. */
    public static long waitingForMagic(Collection<MobDefinition> mobs, Spells magic) {
        return magic != Spells.NONE ? 0 : mobs.stream().flatMap(mob -> mob.attacks().list().stream())
                .filter(attack -> SpellAction.spells(attack).findAny().isPresent()).count();
    }

    private static void altar(String at, EncounterDefinition altar, Collection<MobDefinition> mobs,
            Collection<EncounterDefinition> altars, Known known, List<String> problems) {

        MobDefinition mob = mobs.stream().filter(m -> m.id().equals(altar.mobId())).findFirst().orElse(null);
        if (mob == null) {
            problems.add(at + "el mob '" + altar.mobId() + "' no existe");
        } else if (mob.attacks().list().stream().noneMatch(attack -> SpellAction.spells(attack).findAny().isEmpty()
                && (attack.shape() == Shape.MARKS || attack.atTarget())
                && attack.maxRange() >= TOWER)) {
            problems.add(at + "ningún ataque de " + mob.id() + " llega a quien se suba a una torre (MARKS o at: TARGET con"
                    + " range hasta " + (int) TOWER + " o más)");
        }
        for (String block : List.of(altar.center(), altar.corners())) {
            if (!known.block().test(block)) {
                problems.add(at + "el bloque '" + block + "' no existe");
            }
        }
        altar.biomes().stream().filter(known.biome().negate()).forEach(biome -> problems.add(
                at + "el bioma '" + biome + "' no existe en este servidor"));
        altar.regions().stream().filter(region -> !known.regions().contains(region)).forEach(region -> problems.add(
                at + "la región '" + region + "' no existe en regions/"));
        if (!known.item().test(altar.offeringItem())) {
            problems.add(at + "la ofrenda '" + altar.offeringItem() + "' no existe");
        }
        altars.stream().filter(other -> other.id().compareTo(altar.id()) > 0 && other.center().equals(altar.center())
                && other.corners().equals(altar.corners()) && (other.biomes().isEmpty() || altar.biomes().isEmpty()
                        || other.biomes().stream().anyMatch(altar.biomes()::contains)))
                .forEach(other -> problems.add(at + "tiene la misma forma que '" + other.id()
                        + "' y comparten bioma: solo saldrá uno de los dos"));
    }

}
