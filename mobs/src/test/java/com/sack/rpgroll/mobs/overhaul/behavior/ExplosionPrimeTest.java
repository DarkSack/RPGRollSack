package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.action.ExplosionScope;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.World;
import org.bukkit.entity.Creeper;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionEffect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lo que pasa justo antes de explotar, cuando aún se puede cambiar lo que hará la vanilla. */
class ExplosionPrimeTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final Creeper creeper = mock(Creeper.class);
    private final World world = mock(World.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final ExplosionPrimeEvent prime = new ExplosionPrimeEvent(creeper, 3f, false);

    @BeforeEach
    void setUp() {
        when(creeper.getUniqueId()).thenReturn(UUID.randomUUID());
        when(creeper.getWorld()).thenReturn(world);
        when(creeper.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(runtime.variantOf(creeper)).thenReturn(Optional.of(variant));
    }

    private static PotionEffect effect(boolean infinite, boolean ambient, boolean particles) {
        PotionEffect effect = mock(PotionEffect.class);
        when(effect.isInfinite()).thenReturn(infinite);
        when(effect.isAmbient()).thenReturn(ambient);
        when(effect.hasParticles()).thenReturn(particles);
        return effect;
    }

    /** La nube vanilla del creeper reparte sus efectos: los permanentes de un rasgo quedarían para siempre. */
    @Test
    void traitEffectsDoNotReachTheLingeringCloud() {
        List<PotionEffect> active = List.of(effect(true, true, false), effect(false, false, true));
        when(creeper.getActivePotionEffects()).thenReturn(active);

        new TraitEngine(runtime, mock(MobContextTags.class), mock(TraitManager.class)).onPrimed(prime);

        verify(creeper, times(1)).removePotionEffect(any());
    }

    /** Igual con la invisibilidad del modelo, también en un creeper con modelo de mobs/ (sin variante). */
    @Test
    void modelInvisibilityDoesNotReachTheCloud() {
        when(runtime.variantOf(creeper)).thenReturn(Optional.empty());
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            new TraitEngine(runtime, mock(MobContextTags.class), mock(TraitManager.class)).onPrimed(prime);
            models.verify(() -> ModelsIntegration.reveal(creeper));
        }
    }

    private List<Boolean> blocksAllowedWhenRun(boolean griefing) {
        MobSkill skill = new MobSkill("burst", "burst", MobTrigger.EXPLODE, 0, 100, null, null);
        when(variant.id()).thenReturn("cave_creeper");
        when(variant.skills()).thenReturn(List.of(skill));
        MobConditionEvaluator conditions = mock(MobConditionEvaluator.class);
        when(conditions.evaluateAll(any(), any())).thenReturn(true);

        List<Boolean> seen = new ArrayList<>();
        ActionRegistry actions = mock(ActionRegistry.class);
        doAnswer(call -> seen.add(ExplosionScope.blocksAllowed())).when(actions).executeAll(any(), any());

        // GameRule necesita el registro de un servidor.
        try (MockedStatic<ExplosionScope> scope = mockStatic(ExplosionScope.class, CALLS_REAL_METHODS)) {
            scope.when(() -> ExplosionScope.griefing(world)).thenReturn(griefing);
            new VariantHooks(runtime, mock(BehaviorManager.class), mock(LootTableManager.class), actions, conditions,
                    null).onPrimed(prime);
        }
        return seen;
    }

    /** Con mobGriefing apagado el servidor no lanza EntityExplodeEvent: las habilidades salen aquí, sin bloques. */
    @Test
    void abilitiesStillRunWithoutMobGriefing() {
        assertEquals(List.of(false), blocksAllowedWhenRun(false));
    }

    @Test
    void withMobGriefingTheyWaitForTheExplosion() {
        assertEquals(List.of(), blocksAllowedWhenRun(true));
    }
}
