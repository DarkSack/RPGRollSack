package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.instance.MobInstanceService;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un zombi de mobs/ que se ahogaba pasaba a ser un ahogado vanilla. */
class OwnMobTransformTest {

    private final MobInstanceService instances = mock(MobInstanceService.class);
    private final MobManager mobs = mock(MobManager.class);
    private final LivingEntity creature = mock(LivingEntity.class);

    private boolean cancelled(String yaml, TransformReason reason) throws Exception {
        if (yaml != null) {
            YamlConfiguration config = new YamlConfiguration();
            config.loadFromString(yaml);
            MobDefinition definition = new MobParser().parse(config);
            when(instances.getDefinitionId(creature)).thenReturn(Optional.of(definition.id()));
            when(mobs.get(definition.id())).thenReturn(Optional.of(definition));
        } else {
            when(instances.getDefinitionId(creature)).thenReturn(Optional.empty());
        }
        EntityTransformEvent event = new EntityTransformEvent(creature, List.of(creature), reason);
        new OwnMobTransformListener(instances, mobs).onTransform(event);
        return event.isCancelled();
    }

    @Test
    void anOwnMobKeepsBeingItself() throws Exception {
        String goblin = "id: goblin\nbase-entity-type: ZOMBIE\n";
        assertEquals(true, cancelled(goblin, TransformReason.DROWNED));
        assertEquals(false, cancelled(goblin, TransformReason.SPLIT), "un slime se divide al morir");
    }

    @Test
    void theYamlCanAllowIt() throws Exception {
        assertEquals(false, cancelled("id: goblin\nbase-entity-type: ZOMBIE\ncustom-data:\n  can-transform: true\n",
                TransformReason.DROWNED));
    }

    @Test
    void vanillaCreaturesAreLeftAlone() throws Exception {
        assertEquals(false, cancelled(null, TransformReason.DROWNED));
    }

    /** Su archivo ya no está: sigue siendo de RPGRoll y no se pierde. */
    @Test
    void aMobWithoutItsFileIsKeptToo() {
        when(instances.getDefinitionId(creature)).thenReturn(Optional.of("borrado"));
        when(mobs.get("borrado")).thenReturn(Optional.empty());
        EntityTransformEvent event = new EntityTransformEvent(creature, List.of(creature), TransformReason.DROWNED);
        new OwnMobTransformListener(instances, mobs).onTransform(event);
        assertEquals(true, event.isCancelled());
    }
}
