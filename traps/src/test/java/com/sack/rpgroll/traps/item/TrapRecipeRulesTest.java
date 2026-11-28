package com.sack.rpgroll.traps.item;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TrapRecipeRulesTest {

    private static final Map<Character, Material> KEYS =
            Map.of('I', Material.IRON_INGOT, 'T', Material.TNT);

    @Test
    void acceptsValidShape() {
        assertTrue(TrapRecipeRules.problem(List.of("ITI", "T T"), KEYS).isEmpty());
    }

    @Test
    void rejectsUnusedKey() {
        assertTrue(TrapRecipeRules.problem(List.of("III"), KEYS).isPresent());
    }

    @Test
    void rejectsLetterWithoutKey() {
        assertTrue(TrapRecipeRules.problem(List.of("IXI"), KEYS).isPresent());
    }

    @Test
    void rejectsRaggedRows() {
        assertTrue(TrapRecipeRules.problem(List.of("IT", "ITI"), KEYS).isPresent());
    }
}
