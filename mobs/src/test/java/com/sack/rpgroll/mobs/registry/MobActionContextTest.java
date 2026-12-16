package com.sack.rpgroll.mobs.registry;

import com.sack.rpgroll.mobs.core.MobCategory;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobModel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MobActionContextTest {

    private static MobDefinition definition() {
        return new MobDefinition("goblin", MobCategory.NORMAL, "Goblin", null, 1, null, null, null,
                MobModel.defaults("ZOMBIE"), null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void threeArgUsesDefinitionName() {
        assertEquals("Goblin", new MobActionContext(null, definition(), null).displayName());
    }

    @Test
    void explicitNameWins() {
        assertEquals("Creeper del lodazal",
                new MobActionContext(null, null, null, "Creeper del lodazal").displayName());
    }
}
