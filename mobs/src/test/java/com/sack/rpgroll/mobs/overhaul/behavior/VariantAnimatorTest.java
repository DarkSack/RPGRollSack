package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRules;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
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

    private <T extends LivingEntity> T instead(Class<T> kind) {
        T animal = mock(kind);
        when(animal.getUniqueId()).thenReturn(id);
        when(runtime.variantOf(animal)).thenReturn(Optional.of(variant));
        bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(animal);
        return animal;
    }

    @Test
    void aScaredArmadilloRollsUpUntilItCalmsDown() {
        Armadillo armadillo = instead(Armadillo.class);
        when(armadillo.getState()).thenReturn(Armadillo.State.IDLE, Armadillo.State.ROLLING, Armadillo.State.SCARED,
                Armadillo.State.IDLE);
        for (int i = 0; i < 4; i++) {
            animator.run();
        }
        models.verify(() -> ModelsIntegration.overlay(armadillo, "rolled", true), times(1));
        models.verify(() -> ModelsIntegration.stop(armadillo), times(1));
    }

    private void woolBones(String... bones) {
        when(variant.rules()).thenReturn(new VariantRules(null, Set.of(), Set.of(), true, Map.of(), true, Set.of(),
                0.5, Set.of(bones)));
    }

    private void painted(Sheep sheep, DyeColor color, int times) {
        models.verify(() -> ModelsIntegration.paint(sheep, Set.of("wool"), color.getColor()), times(times));
    }

    @Test
    void theWoolTakesTheColourOfTheSheep() {
        woolBones("wool");
        Sheep sheep = instead(Sheep.class);
        when(sheep.getColor()).thenReturn(DyeColor.BLACK);
        animator.run();
        animator.run();
        painted(sheep, DyeColor.BLACK, 1);

        when(sheep.getColor()).thenReturn(DyeColor.RED);
        animator.run();
        painted(sheep, DyeColor.RED, 1);
    }

    /** FMM pone el modelo rojo al recibir un golpe y después le quita cualquier color: hay que volver a teñirlo. */
    @Test
    void theWoolIsPaintedAgainAfterAHit() {
        woolBones("wool");
        Sheep sheep = instead(Sheep.class);
        when(sheep.getColor()).thenReturn(DyeColor.RED);
        animator.run();
        for (int ticks = 20; ticks >= 0; ticks -= 2) {
            when(sheep.getNoDamageTicks()).thenReturn(ticks);
            animator.run();
        }
        painted(sheep, DyeColor.RED, 2);
    }

    @Test
    void withoutWoolBonesNothingIsPainted() {
        Sheep sheep = instead(Sheep.class);
        when(sheep.getColor()).thenReturn(DyeColor.RED);
        animator.run();
        models.verify(() -> ModelsIntegration.paint(any(), any(), any()), never());
    }

    /** Para montarlo, el cliente tiene que saber que hay un cerdo debajo del modelo y que lleva silla. */
    @Test
    void aSaddledPigIsShownToTheClients() {
        Pig pig = instead(Pig.class);
        animator.run();
        models.verify(() -> ModelsIntegration.showMount(pig), never());

        when(pig.hasSaddle()).thenReturn(true);
        animator.run();
        animator.run();
        models.verify(() -> ModelsIntegration.showMount(pig), times(2));
    }

    @Test
    void aShearedSheepLosesItsWoolUntilItGrowsBack() {
        Sheep sheep = instead(Sheep.class);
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
