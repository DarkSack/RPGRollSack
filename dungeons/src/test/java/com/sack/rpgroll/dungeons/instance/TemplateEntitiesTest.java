package com.sack.rpgroll.dungeons.instance;

import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.PolarBear;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class TemplateEntitiesTest {

    @Test
    void entityInTheFirstBlockStaysInTheRotatedFirstBlock() {
        // El bloque (0,0) girado 90° acaba en la celda x=0 (rango 0..1): el centro de una entidad ahí también.
        assertArrayEquals(new double[] { 0.5, 0.5 }, TemplateEntities.rotate(0.5, 0.5, StructureRotation.CLOCKWISE_90));
        assertArrayEquals(new double[] { -1.5, 2.5 },
                TemplateEntities.rotate(2.5, 2.5, StructureRotation.CLOCKWISE_90));
        assertArrayEquals(new double[] { 0.5, 0.5 },
                TemplateEntities.rotate(0.5, 0.5, StructureRotation.CLOCKWISE_180));
    }

    @Test
    void livingMobsFromTheCaptureAreSkipped() {
        assertTrue(TemplateEntities.decorative(mock(ItemFrame.class)));
        assertTrue(TemplateEntities.decorative(mock(ArmorStand.class)));
        assertFalse(TemplateEntities.decorative(mock(PolarBear.class)));
    }
}
