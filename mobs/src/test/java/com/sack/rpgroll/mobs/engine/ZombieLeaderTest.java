package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Husk;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

/** Un jefe sobre un zombi no hereda la vida extra del zombi «líder»: tiene la de su YAML. */
class ZombieLeaderTest {

    private static final class Stop extends RuntimeException {
    }

    @Test
    void aBossOnAZombieIsNeverALeader() {
        Husk husk = mock(Husk.class);
        AttributeInstance health = mock(AttributeInstance.class);
        AttributeInstance reinforcements = mock(AttributeInstance.class);
        MobInstanceService instances = mock(MobInstanceService.class);
        // Lo que sigue (modelo, atributos, jefe) necesita un servidor: basta con que el bono ya no esté.
        doThrow(new Stop()).when(instances).setDefinitionId(any(), any());
        MobDefinition boss = new MobDefinition("boss", null, null, null, 1, null, null, null,
                MobModel.defaults("HUSK"), null, null, null, null, null, null, null, null, null, null, null, null);
        try (MockedStatic<VariantApplier> attributes = mockStatic(VariantApplier.class)) {
            attributes.when(() -> VariantApplier.instance(husk, "max_health")).thenReturn(health);
            attributes.when(() -> VariantApplier.instance(husk, "spawn_reinforcements")).thenReturn(reinforcements);
            MobEngine engine = new MobEngine(null, null, instances, null, null, null);
            assertThrows(Stop.class, () -> engine.adopt(husk, boss, true));
        }
        NamespacedKey bonus = NamespacedKey.minecraft("leader_zombie_bonus");
        verify(health).removeModifier(bonus);
        verify(reinforcements).removeModifier(bonus);
    }
}
