package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRules;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Sheep;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

/** El modelo enseña lo que la criatura invisible no puede: la mecha que se hincha y lo que pidan los rasgos. */
class VariantAnimatorTest {

    private final UUID id = UUID.randomUUID();
    private final Creeper creeper = mock(Creeper.class);
    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final TraitEngine traits = mock(TraitEngine.class);
    private final Hiding hiding = mock(Hiding.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final VariantAnimator animator = new VariantAnimator(runtime, traits);

    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ModelsIntegration> models;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        models = mockStatic(ModelsIntegration.class);
        bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(creeper);
        when(creeper.getUniqueId()).thenReturn(id);
        when(runtime.modeled()).thenReturn(Set.of(id));
        when(variant.rules()).thenReturn(VariantRules.NONE);
        when(traits.hiding()).thenReturn(hiding);
        when(runtime.variantOf(creeper)).thenReturn(Optional.of(variant));
        models.when(() -> ModelsIntegration.overlay(any(), anyString(), anyBoolean())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        models.close();
    }

    private void fuse(int... ticks) {
        for (int tick : ticks) {
            when(creeper.getFuseTicks()).thenReturn(tick);
            animator.run();
        }
    }

    @Test
    void fusePlaysOnceWhileItBurns() {
        fuse(0, 2, 4, 6);
        models.verify(() -> ModelsIntegration.overlay(creeper, "fuse", false), times(1));
        models.verify(() -> ModelsIntegration.stop(creeper), never());
    }

    @Test
    void fuseStopsWhenTheCreeperGivesUp() {
        fuse(2, 4, 3, 1, 0);
        models.verify(() -> ModelsIntegration.stop(creeper), times(1));
    }

    @Test
    void aTraitAnimationLoopsUntilItEnds() {
        when(traits.animation(creeper, variant)).thenReturn("burrow", "burrow", null);
        fuse(0, 0, 0);
        models.verify(() -> ModelsIntegration.overlay(creeper, "burrow", true), times(1));
        models.verify(() -> ModelsIntegration.stop(creeper), times(1));
    }

    @Test
    void theFuseWinsOverATrait() {
        when(traits.animation(creeper, variant)).thenReturn("burrow");
        fuse(0, 2);
        models.verify(() -> ModelsIntegration.overlay(creeper, "fuse", false));
    }

    @Test
    void theRevealAnimationDoesNotLoop() {
        when(traits.animation(creeper, variant)).thenReturn("hide", "reveal", null);
        when(hiding.once(creeper)).thenReturn(false, true);
        fuse(0, 0, 0);
        models.verify(() -> ModelsIntegration.overlay(creeper, "hide", true));
        models.verify(() -> ModelsIntegration.overlay(creeper, "reveal", false));
    }

    @Test
    void aShearedSheepLosesItsWoolUntilItGrowsBack() {
        Sheep sheep = mock(Sheep.class);
        when(sheep.getUniqueId()).thenReturn(id);
        when(runtime.variantOf(sheep)).thenReturn(Optional.of(variant));
        bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(sheep);
        animator.run();
        models.verify(() -> ModelsIntegration.overlay(any(), anyString(), anyBoolean()), never());

        when(sheep.isSheared()).thenReturn(true);
        animator.run();
        animator.run();
        models.verify(() -> ModelsIntegration.overlay(sheep, "sheared", true), times(1));

        when(sheep.isSheared()).thenReturn(false);
        animator.run();
        models.verify(() -> ModelsIntegration.stop(sheep), times(1));
    }

    @Test
    void aModelCanNameItsFuseOtherwise() {
        when(variant.rules()).thenReturn(new VariantRules(null, Set.of(), Set.of(), true, Map.of("fuse", "hinchar")));
        fuse(0, 2);
        models.verify(() -> ModelsIntegration.overlay(creeper, "hinchar", false));
    }
}
