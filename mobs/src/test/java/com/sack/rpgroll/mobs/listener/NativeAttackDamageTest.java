package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.instance.MobInstanceService;

import org.bukkit.Difficulty;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El golpe vanilla de un mob propio lleva el {@code damage} de su definición (antes solo el mordisco de la IA). */
class NativeAttackDamageTest {

    private final MobEngine engine = mock(MobEngine.class);
    private final MobInstanceService instances = mock(MobInstanceService.class);
    private final MobManager mobs = mock(MobManager.class);
    private final MobCombatListener listener = new MobCombatListener(engine, instances, mobs, mock(JavaPlugin.class));
    private final Husk mob = mock(Husk.class);
    private final World world = mock(World.class);
    private ActiveMobState state;

    @BeforeEach
    void setUp() {
        when(mob.getUniqueId()).thenReturn(UUID.randomUUID());
        when(instances.sizeDamageFactor(any())).thenReturn(1.0);
        when(engine.rollAttackDamage(any(), any())).thenCallRealMethod();
        when(engine.rollAttackDamage(any())).thenCallRealMethod();
        when(world.getDifficulty()).thenReturn(Difficulty.NORMAL);
    }

    private void define(String stats) {
        define(stats, "");
    }

    private void define(String stats, String ai) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString("id: jotunn\nbase-entity-type: HUSK\nstats: {" + stats + "}\nai: {" + ai + "}\n");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        MobDefinition definition = new MobParser().parse(yaml);
        when(instances.getDefinitionId(mob)).thenReturn(Optional.of("jotunn"));
        when(mobs.get("jotunn")).thenReturn(Optional.of(definition));
        state = new ActiveMobState(mob.getUniqueId(), "jotunn", definition.skills());
        when(engine.getState(mob.getUniqueId())).thenReturn(Optional.of(state));
    }

    private EntityDamageByEntityEvent hit(Entity damager, DamageCause cause, Class<? extends LivingEntity> victimType) {
        LivingEntity victim = mock(victimType);
        when(victim.getWorld()).thenReturn(world);
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(victim);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenReturn(3.0);
        listener.onNativeAttack(event);
        return event;
    }

    @Test
    void meleeUsesDefinitionDamage() {
        define("damage: 38");
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setDamage(eq(38.0, 1e-9));
    }

    @Test
    void meleeCooldownHoldsBackTheNativeBite() {
        define("damage: 38", "melee-cooldown: 2s");
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class), never()).setCancelled(true);
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setCancelled(true);
    }

    @Test
    void withoutMeleeCooldownVanillaKeepsItsPace() {
        define("damage: 38");
        hit(mob, DamageCause.ENTITY_ATTACK, Villager.class);
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class), never()).setCancelled(true);
    }

    @Test
    void phaseMultiplierReachesNativeMelee() {
        define("damage: 38");
        state.setStatMultipliers(Map.of("damage", 1.35));
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setDamage(eq(51.3, 1e-9));
    }

    @Test
    void phaseMultiplierWithoutDamageStatScalesVanilla() {
        define("health: 10");
        state.setStatMultipliers(Map.of("damage", 2.0));
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setDamage(eq(6.0, 1e-9));
    }

    @Test
    void withoutDamageStatVanillaStays() {
        define("health: 10");
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class), never()).setDamage(anyDouble());
    }

    @Test
    void arrowUsesShooterDefinition() {
        define("damage: 13");
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(mob);
        when(arrow.getScoreboardTags()).thenReturn(Set.of());
        verify(hit(arrow, DamageCause.PROJECTILE, Villager.class)).setDamage(eq(13.0, 1e-9));
    }

    @Test
    void evokerFangsUseOwnerDefinition() {
        define("damage: 26");
        EvokerFangs fangs = mock(EvokerFangs.class);
        when(fangs.getOwner()).thenReturn(mob);
        verify(hit(fangs, DamageCause.MAGIC, Villager.class)).setDamage(eq(26.0, 1e-9));
    }

    @Test
    void skillArrowKeepsItsOwnDamage() {
        define("damage: 13");
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(mob);
        when(arrow.getScoreboardTags()).thenReturn(Set.of(ScriptedDamage.PROJECTILE_TAG));
        verify(hit(arrow, DamageCause.PROJECTILE, Villager.class), never()).setDamage(anyDouble());
    }

    @Test
    void skillDamageIsNotReplaced() {
        define("damage: 38");
        EntityDamageByEntityEvent[] event = new EntityDamageByEntityEvent[1];
        ScriptedDamage.run(() -> event[0] = hit(mob, DamageCause.ENTITY_ATTACK, Villager.class));
        verify(event[0], never()).setDamage(anyDouble());
        // Al salir del bloque vuelve a ser un golpe normal.
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setDamage(eq(38.0, 1e-9));
    }

    @Test
    void explosionKeepsVanillaDamage() {
        define("damage: 38");
        verify(hit(mob, DamageCause.ENTITY_EXPLOSION, Villager.class), never()).setDamage(anyDouble());
    }

    @Test
    void missCancelsTheHit() {
        define("damage: 38, accuracy: 0.0000000001");
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setCancelled(true);
    }

    @Test
    void difficultyScalesHitsOnPlayersLikeVanilla() {
        define("damage: 12");
        when(world.getDifficulty()).thenReturn(Difficulty.HARD);
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Player.class)).setDamage(eq(18.0, 1e-9));
        when(world.getDifficulty()).thenReturn(Difficulty.EASY);
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Player.class)).setDamage(eq(7.0, 1e-9));
        verify(hit(mob, DamageCause.ENTITY_ATTACK, Villager.class)).setDamage(eq(12.0, 1e-9));
    }
}
