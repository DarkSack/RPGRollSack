package com.sack.rpgroll.mobs.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefinitionIndexTest {

    private static MobDefinition def(String id, String type, boolean natural) {
        SpawnRules rules = new SpawnRules(null, null, null, -1, -1, null, -64, 320, 0, natural, 1);
        return new MobDefinition(id, MobCategory.NORMAL, null, null, 1, null, null, null,
                MobModel.defaults(type), null, null, null, null, null, null, null, null, null, null, rules, null);
    }

    @Test
    void onlyNaturalOfType() {
        DefinitionIndex index = new DefinitionIndex();
        index.rebuild(List.of(def("a", "ZOMBIE", true), def("b", "ZOMBIE", false), def("c", "SKELETON", true)));

        assertEquals(1, index.naturalFor("ZOMBIE").size());
        assertEquals("a", index.naturalFor("ZOMBIE").get(0).id());
    }

    @Test
    void caseInsensitive() {
        DefinitionIndex index = new DefinitionIndex();
        index.rebuild(List.of(def("a", "ZOMBIE", true)));

        assertEquals(index.naturalFor("ZOMBIE"), index.naturalFor("zombie"));
        assertEquals(0, index.naturalFor("CREEPER").size());
    }
}
