package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRules;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/** FreeMinecraftModels no lanza {@code attack} en los golpes: lo pide RPGRoll-Mobs. */
class AttackAnimationTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final VariantHooks hooks = new VariantHooks(runtime, mock(BehaviorManager.class),
            mock(LootTableManager.class), mock(ActionRegistry.class), mock(MobConditionEvaluator.class), null);

    private <T extends LivingEntity> T variantMob(Class<T> type) {
        T mob = mock(type);
        when(mob.getUniqueId()).thenReturn(UUID.randomUUID());
        when(runtime.variantOf(mob)).thenReturn(Optional.of(variant));
        when(variant.id()).thenReturn("mi_variante");
        when(variant.rules()).thenReturn(VariantRules.NONE);
        return mob;
    }

    private void hit(Entity damager) {
        Player player = mock(Player.class);
        when(runtime.variantOf(player)).thenReturn(Optional.empty());
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(player);
        hooks.onDamageByEntity(event);
    }

    @Test
    void aMeleeHitPlaysTheAttack() {
        Zombie zombie = variantMob(Zombie.class);
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            hit(zombie);
            models.verify(() -> ModelsIntegration.playAttack(zombie, "attack"));
        }
    }

    /** Con arco, al soltar la flecha y no otra vez cuando llega. */
    @Test
    void anArcherPlaysItWhenShootingAndNotOnImpact() {
        Skeleton skeleton = variantMob(Skeleton.class);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(skeleton);
        EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(skeleton);

        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            hit(arrow);
            models.verify(() -> ModelsIntegration.playAttack(any(), any()), never());
            hooks.onShoot(shot);
            models.verify(() -> ModelsIntegration.playAttack(skeleton, "attack"));
        }
    }

    /** Los demás proyectiles también avisan al salir: animar otra vez al acertar lo repetiría. */
    @Test
    void otherProjectilesPlayItWhenLaunchedAndNotOnImpact() {
        Skeleton thrower = variantMob(Skeleton.class);
        SmallFireball ball = mock(SmallFireball.class);
        when(ball.getShooter()).thenReturn(thrower);
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            hit(ball);
            models.verify(() -> ModelsIntegration.playAttack(any(), any()), never());
            ProjectileLaunchEvent launch = mock(ProjectileLaunchEvent.class);
            when(launch.getEntity()).thenReturn(ball);
            hooks.onLaunch(launch);
            models.verify(() -> ModelsIntegration.playAttack(thrower, "attack"));
        }
    }

}
