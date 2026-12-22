package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.attack.Moment.Fact;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MomentTest {

    private static Moment moment(Set<Fact> facts, Double... distances) {
        return new Moment(facts, List.of(distances));
    }

    private static AttackDefinition attack(Shape shape, Map<String, Double> when) {
        return new AttackDefinition("a", 10, 0, 0, 20, shape, false, 5, 2, 90, 2, 8, 24, "CRIT", null, null, List.of(),
                List.of(), List.of(), when, null, 0);
    }

    @Test
    void nothingSpecialChangesNothing() {
        for (Shape shape : Shape.values()) {
            assertEquals(1, moment(Set.of(), 6.0).factor(attack(shape, Map.of())), shape.name());
        }
    }

    @Test
    void byShapeWhenTheFileSaysNothing() {
        assertEquals(2, moment(Set.of(), 2.0, 3.0).factor(attack(Shape.CIRCLE, Map.of())), "dos dentro del círculo");
        assertEquals(1, moment(Set.of(), 2.0, 9.0).factor(attack(Shape.CIRCLE, Map.of())), "uno está fuera");
        assertEquals(2, moment(Set.of(Fact.FAR), 12.0).factor(attack(Shape.LINE, Map.of())));
        assertEquals(2, moment(Set.of(Fact.CLOSE), 2.0).factor(attack(Shape.CONE, Map.of())));
        assertEquals(2, moment(Set.of(Fact.UNREACHABLE), 9.0).factor(attack(Shape.MARKS, Map.of())));
    }

    @Test
    void whatTheFileSaysReplacesTheShape() {
        AttackDefinition attack = attack(Shape.CIRCLE, Map.of("healing", 4.0, "still", 1.5));
        assertEquals(1, moment(Set.of(), 2.0, 3.0).factor(attack));
        assertEquals(6, moment(Set.of(Fact.HEALING, Fact.STILL), 2.0).factor(attack));
    }

    @Test
    void zeroForbidsIt() {
        assertEquals(0, moment(Set.of(Fact.BEHIND), 2.0).factor(attack(Shape.CONE, Map.of("behind", 0.0))));
    }

    @Test
    void aBlowThatCannotReachSomeoneUpHighIsNotWasted() {
        Moment high = moment(Set.of(Fact.UNREACHABLE), 7.0);
        assertEquals(0, high.factor(attack(Shape.CONE, Map.of("close", 2.0))));
        assertEquals(0, high.factor(attack(Shape.CIRCLE, Map.of())));
        assertEquals(1, high.factor(attack(Shape.CONE, Map.of("unreachable", 1.0))), "si el archivo lo dice, vale");
        AttackDefinition under = new AttackDefinition("a", 10, 0, 0, 20, Shape.CIRCLE, true, 5, 2, 90, 2, 8, 24, "CRIT",
                null, null, List.of(), List.of(), List.of());
        assertEquals(1, high.factor(under), "at: TARGET sale bajo sus pies");
    }

    @Test
    void readAndWritten() throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("list:\n  stomp:\n    when: {Crowd: 3, close: 2}\n    then: roots\n  roots: {}\n");
        AttackSet set = AttackParser.parse(yaml);
        assertEquals(Map.of("crowd", 3.0, "close", 2.0), set.list().getFirst().when());
        assertEquals("roots", set.list().getFirst().then());

        YamlConfiguration again = new YamlConfiguration();
        AttackParser.toYaml(set, actions -> List.of()).forEach(again::set);
        YamlConfiguration loaded = new YamlConfiguration();
        loaded.loadFromString(again.saveToString());
        assertEquals(set, AttackParser.parse(loaded));
    }

}
