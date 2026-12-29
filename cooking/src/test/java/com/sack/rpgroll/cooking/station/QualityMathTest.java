package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QualityMathTest {

    private static final ContentRegistry CONTENT = Bundled.get();

    private static double tool(String id) {
        return QualityMath.tool(CONTENT, CONTENT.item(id).orElseThrow());
    }

    @Test
    void theWeightsAddUpToAHundred() {
        assertEquals(100, QualityMath.INGREDIENTS + QualityMath.LEVEL + QualityMath.TOOL + QualityMath.MASTERY);
        assertEquals(Quality.LEGENDARY, new QualityMath.Guess(100, 1, new QualityMath.Skill(1, 1, 0)).worst());
        assertEquals(5, new QualityMath.Skill(0, 0, 5).points());
    }

    @Test
    void aBeginnerWithCommonThingsNeverGetsMoreThanCommon() {
        assertEquals(Quality.COMMON, QualityMath.quality(Quality.COMMON.worth, 1, QualityMath.LUCK));
        assertEquals(Quality.COMMON, QualityMath.quality(Quality.COMMON.worth, 0.2, -QualityMath.LUCK));
    }

    @Test
    void knivesGoFromWorstToBest() {
        assertEquals(List.of(20L, 40L, 60L, 80L, 100L), Stream.of("knife_stone", "knife_copper", "knife_iron", "knife_diamond", "knife_netherite")
                .map(id -> Math.round(tool(id) * 100)).toList());
    }

    @Test
    void withoutChoiceTheToolIsNeutral() {
        assertEquals(0.6, QualityMath.tool(CONTENT, null));
        CookItem ladle = CONTENT.items().stream().filter(i -> "ladle".equals(i.utensil())).findFirst().orElseThrow();
        assertEquals(0.6, QualityMath.tool(CONTENT, ladle));
    }
}
