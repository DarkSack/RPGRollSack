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
        assertEquals(new TrapDetailPose(1.0, 1.0), TrapDetailPose.revealed());
    }

    @Test
    void detailFullHaceLaArmadaIgualALaRevelada() {
        assertEquals(TrapDetailPose.revealed(), TrapDetailPose.armed(config(0.3, -0.2, true)));
    }
}
