package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Evoker;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Spellcaster;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntitySpellCastEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** SHOOT vale para lo que sale sin arco, y CAST para los hechizos. */
class LaunchAndCastTest {

    private static final String YAML = """
            id: prueba
            entity: BLAZE
            skills:
              - {id: tiro, trigger: SHOOT, chance: 100, actions: [{type: PUSH}]}
              - {id: golpe, trigger: ATTACK, chance: 100, actions: [{type: PULL}]}
              - {id: hechizo, trigger: CAST, chance: 100, actions: [{type: HEAL}]}
            """;

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final ActionRegistry actions = mock(ActionRegistry.class);
    private final MobConditionEvaluator conditions = mock(MobConditionEvaluator.class);
    private final VariantHooks hooks = new VariantHooks(runtime, mock(BehaviorManager.class),
            mock(LootTableManager.class), actions, conditions, null);
    private final List<String> ran = new ArrayList<>();
    private final Player prey = mock(Player.class);

    LaunchAndCastTest() {
        when(conditions.evaluateAll(any(), any())).thenReturn(true);
        doAnswer(call -> {
            List<MobAction> list = call.getArgument(0);
            MobActionContext context = call.getArgument(1);
            ran.add(list.get(0).type() + (context.target() == prey ? " a la presa" : ""));
            return null;
        }).when(actions).executeAll(anyList(), any());
    }

    private <T extends Mob> T variantMob(Class<T> type) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(YAML);
        VariantDefinition variant = new VariantParser().parse(yaml);
        T mob = mock(type);
        when(mob.getUniqueId()).thenReturn(UUID.randomUUID());
        when(mob.getTarget()).thenReturn(prey);
        when(runtime.variantOf(mob)).thenReturn(Optional.of(variant));
        return mob;
    }

    private List<String> launch(Class<? extends Projectile> type, Mob shooter) {
        Projectile projectile = mock(type);
        when(projectile.getShooter()).thenReturn(shooter);
        ProjectileLaunchEvent event = mock(ProjectileLaunchEvent.class);
        when(event.getEntity()).thenReturn(projectile);
        ran.clear();
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            hooks.onLaunch(event);
        }
        return List.copyOf(ran);
    }

    @Test
    void fireballsAndTridentsCountAsShooting() throws Exception {
        assertEquals(List.of("PUSH a la presa"), launch(SmallFireball.class, variantMob(Blaze.class)));
        assertEquals(List.of("PUSH a la presa"), launch(Trident.class, variantMob(Drowned.class)));
    }

    /** Una habilidad de SHOOT que lance algo no puede volver a dispararse a sí misma. */
    @Test
    void whatASkillLaunchesIsNotAShot() throws Exception {
        Blaze blaze = variantMob(Blaze.class);
        SmallFireball ball = mock(SmallFireball.class);
        when(ball.getShooter()).thenReturn(blaze);
        when(ball.getScoreboardTags()).thenReturn(Set.of(ScriptedDamage.PROJECTILE_TAG));
        ProjectileLaunchEvent event = mock(ProjectileLaunchEvent.class);
        when(event.getEntity()).thenReturn(ball);
        hooks.onLaunch(event);
        assertEquals(List.of(), ran);
    }

    /** Los colmillos no son un proyectil, pero muerden por su dueño. */
    @Test
    void evokerFangsAttackForTheirOwner() throws Exception {
        Evoker evoker = variantMob(Evoker.class);
        EvokerFangs fangs = mock(EvokerFangs.class);
        when(fangs.getOwner()).thenReturn(evoker);
        when(runtime.variantOf(prey)).thenReturn(Optional.empty());
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(fangs);
        when(event.getEntity()).thenReturn(prey);
        hooks.onDamageByEntity(event);
        assertEquals(List.of("PULL a la presa"), ran);
    }

    /** El arco ya avisa con su propio evento, y las esquirlas de una habilidad no cuentan como disparo. */
    @Test
    void arrowsAreNotCountedTwice() throws Exception {
        assertEquals(List.of(), launch(Arrow.class, variantMob(Skeleton.class)));
    }

    @Test
    void aSpellRunsItsSkill() throws Exception {
        Evoker evoker = variantMob(Evoker.class);
        EntitySpellCastEvent event = mock(EntitySpellCastEvent.class);
        when(event.getEntity()).thenReturn((Spellcaster) evoker);
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            hooks.onCast(event);
        }
        assertEquals(List.of("HEAL a la presa"), ran);
    }
}
