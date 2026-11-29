package com.sack.rpgroll.traps.display;

import com.sack.rpgroll.traps.item.TrapItemConfig;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrapDetailPoseTest {

    private static TrapItemConfig config(double scale, double yOffset, boolean full) {
        return new TrapItemConfig(true, Material.SMOOTH_STONE, List.of(), Map.of(), scale, yOffset, full);
    }

    @Test
    void poseArmadaPorDefectoEsMediaEscala() {
        TrapDetailPose pose = TrapDetailPose.armed(TrapItemConfig.none());
        assertEquals(0.5, pose.scale());
        assertEquals(0.0, pose.yOffset());
    }

    @Test
    void poseArmadaUsaLosValoresDeLaConfig() {
        TrapDetailPose pose = TrapDetailPose.armed(config(0.3, -0.2, false));
        assertEquals(0.3, pose.scale());
        assertEquals(-0.2, pose.yOffset());
    }

    @Test
    void reveladaEsEscalaUnoYUnoDeAltura() {
        assertEquals(new TrapDetailPose(1.0, 0.0), TrapDetailPose.revealed());
    }

    @Test
    void detailFullHaceLaArmadaIgualALaRevelada() {
        assertEquals(TrapDetailPose.revealed(), TrapDetailPose.armed(config(0.3, -0.2, true)));
    }

    @Test
    void traslacionEsAlturaDeLaBaseMasMediaEscala() {
        // El modelo se dibuja centrado en la entidad: la base queda en yOffset sobre la cara del bloque.
        assertEquals(0.5, TrapDetailPose.revealed().translationY(), 1e-9);
        assertEquals(0.25 - 0.0922, new TrapDetailPose(0.5, -0.0922).translationY(), 1e-9);
    }
}
