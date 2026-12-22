package com.sack.rpgroll.mobs.overhaul.elite;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.registry.ConditionRegistry;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorManager;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorParser;
import com.sack.rpgroll.mobs.overhaul.behavior.Hiding;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantHooks;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantTicker;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultyService;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EliteFightTest {

    private final EliteWorld w = new EliteWorld("{id: vampiric, abilities: [bite]}",
            "{id: fiery, resistances: {fire: 80}, damage: 1.5}", "{id: brutal, damage: 1.2}",
            "{id: blinking, abilities: [pulse], particle: PORTAL}", "{id: volatile, abilities: [boom]}",
            "{id: calm}");
    private final ActionRegistry actions = new ActionRegistry(mock(Plugin.class));
    /** Quién hizo qué, en orden. */
    private final List<String> done = new ArrayList<>();
    private final BehaviorManager behaviors = mock(BehaviorManager.class);
    private final VariantHooks hooks = new VariantHooks(w.variants, behaviors, mock(LootTableManager.class), actions,
            new MobConditionEvaluator(new ConditionRegistry()), null);
    private final DifficultyService difficulty = mock(DifficultyService.class);
    private final Hiding hiding = mock(Hiding.class);
    private final EliteCombat combat = new EliteCombat(w.runtime, hooks, w.traits, difficulty,
            () -> EliteRules.Limits.DEFAULTS);
    private final VariantTicker ticker = new VariantTicker(w.variants, hooks, w.caps);
    private final Player player = mock(Player.class);
    private FakeMob<Zombie> zombie;

    @BeforeEach
    void setUp() {
        when(w.traits.hiding()).thenReturn(hiding);
        when(difficulty.damage(any())).thenReturn(1.0);
        when(behaviors.get(anyString())).thenReturn(Optional.empty());
        behavior("bite", "ATTACK");
        behavior("pulse", "PERIODIC");
        behavior("boom", "DEATH");
        actions.register("MARK", (action, ctx) -> done.add(action.param("value", "")));
        when(w.world.getPlayers()).thenReturn(List.of(player));
        when(player.getLocation()).thenReturn(new Location(w.world, 5, 64, 0));
        ticker.elites(combat);
    }

    @AfterEach
    void tearDown() {
        w.close();
    }

    private void behavior(String id, String trigger) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString("{id: %1$s, skills: [{id: %1$s, trigger: %2$s, cooldown: 60s, actions: [{type: MARK, value: %1$s}]}]}"
                    .formatted(id, trigger));
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        when(behaviors.get(id)).thenReturn(Optional.of(new BehaviorParser().parse(config)));
    }

    private FakeMob<Zombie> elite(String... ids) {
        zombie = w.zombie(20);
        w.applier.apply(zombie.entity, w.all(ids));
        w.runtime.track(zombie.entity);
        return zombie;
    }

    private EntityDamageByEntityEvent hit(Entity damager, LivingEntity victim, DamageCause cause) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        double[] damage = {10};
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(victim);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenAnswer(call -> damage[0]);
        org.mockito.Mockito.doAnswer(call -> damage[0] = call.getArgument(0)).when(event).setDamage(anyDouble());
        combat.onDamaged(event);
        combat.onHit(event);
        combat.afterHit(event);
        return event;
    }

    private void tick() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            if (zombie != null) {
                bukkit.when(() -> Bukkit.getEntity(zombie.entity.getUniqueId())).thenReturn(zombie.entity);
            }
            ticker.run();
        }
    }

    @Test
    void aVampiricOneHeals() {
        elite("vampiric");
        hit(zombie.entity, player, DamageCause.ENTITY_ATTACK);
        assertEquals(List.of("bite"), done);
        // Quien recibe el golpe no muerde.
        hit(player, zombie.entity, DamageCause.ENTITY_ATTACK);
        assertEquals(1, done.size());
    }

    /** Su flecha puede llegar cuando ya cayó: curarla entonces dejaría un muerto en pie. */
    @Test
    void aDeadOneDoesNotBite() {
        elite("vampiric");
        when(zombie.entity.isDead()).thenReturn(true);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(zombie.entity);
        hit(arrow, player, DamageCause.PROJECTILE);
        assertTrue(done.isEmpty());
    }

    /** Parado con el escudo no llega; tapado por corazones dorados, sí. */
    @Test
    @SuppressWarnings("deprecation")
    void aBlockedHitDoesNotBite() {
        elite("vampiric");
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(zombie.entity);
        when(event.getEntity()).thenReturn(player);
        when(event.getFinalDamage()).thenReturn(0.0);
        when(event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING)).thenReturn(-10.0);
        combat.afterHit(event);
        assertTrue(done.isEmpty());
        when(event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING)).thenReturn(0.0);
        combat.afterHit(event);
        assertEquals(List.of("bite"), done);
    }

    /** Lo que hace una habilidad no es un golpe suyo: si no, se dispararían unas a otras. */
    @Test
    void aSkillIsNotAHit() {
        elite("vampiric", "brutal");
        ScriptedDamage.run(() -> assertEquals(10, hit(zombie.entity, player, DamageCause.ENTITY_ATTACK).getDamage()));
        assertTrue(done.isEmpty());
    }

    @Test
    void theSameSkillOfVariantAndEliteDoNotShareCooldown() {
        elite("vampiric");
        VariantDefinition variant = mock(VariantDefinition.class);
        when(variant.id()).thenReturn("hungry");
        when(variant.displayName()).thenReturn("hungry");
        when(variant.abilities()).thenReturn(List.of("bite"));
        hooks.run(com.sack.rpgroll.mobs.core.MobTrigger.ATTACK, zombie.entity, variant, player);
        hit(zombie.entity, player, DamageCause.ENTITY_ATTACK);
        hit(zombie.entity, player, DamageCause.ENTITY_ATTACK);
        assertEquals(List.of("bite", "bite"), done);
    }

    @Test
    void resistsWhatItsFileSays() {
        elite("fiery");
        assertEquals(2, hit(mock(Player.class), zombie.entity, DamageCause.FIRE).getDamage(), 1e-9);
        assertEquals(10, hit(mock(Player.class), zombie.entity, DamageCause.ENTITY_ATTACK).getDamage(), 1e-9);
        verify(w.traits, times(2)).onDamaged(any(), any(), any());
    }

    /** La dificultad ya multiplicó por su cuenta: aquí solo se añade lo que falta hasta el tope. */
    @Test
    void damageHasACeilingWithDifficulty() {
        elite("fiery", "brutal");
        assertEquals(18, hit(zombie.entity, player, DamageCause.ENTITY_ATTACK).getDamage(), 1e-9);
        when(difficulty.damage(zombie.entity)).thenReturn(1.5);
        assertEquals(10 * 2.0 / 1.5, hit(zombie.entity, player, DamageCause.ENTITY_ATTACK).getDamage(), 1e-9);
        // Nunca pega menos por ser élite.
        when(difficulty.damage(zombie.entity)).thenReturn(3.0);
        assertEquals(10, hit(zombie.entity, player, DamageCause.ENTITY_ATTACK).getDamage(), 1e-9);
    }

    @Test
    void anArrowHitsHarder() {
        elite("fiery", "vampiric");
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(zombie.entity);
        assertEquals(15, hit(arrow, player, DamageCause.PROJECTILE).getDamage(), 1e-9);
        assertEquals(List.of("bite"), done);
    }

    @Test
    void aCreeperExplosionHitsHarder() {
        elite("fiery");
        assertEquals(15, hit(zombie.entity, player, DamageCause.ENTITY_EXPLOSION).getDamage(), 1e-9);
    }

    @Test
    void hiddenOnesDoNotGiveThemselvesAway() {
        elite("blinking", "vampiric");
        when(hiding.hidden(zombie.entity)).thenReturn(true);
        tick();
        hit(zombie.entity, player, DamageCause.ENTITY_ATTACK);
        assertTrue(done.isEmpty());
        verify(w.world, never()).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(),
                anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void aVanillaMobTicksToo() {
        elite("blinking");
        when(w.traits.periodic(w.files.get("blinking").behavior())).thenReturn(true);
        tick();
        tick();
        assertEquals(List.of("pulse"), done);
        verify(w.traits, times(2)).onTick(zombie.entity, w.files.get("blinking").behavior());
        verify(w.world, times(2)).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(),
                anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void farFromEveryoneNothingRuns() {
        elite("blinking");
        when(player.getLocation()).thenReturn(new Location(w.world, 90, 64, 0));
        tick();
        assertTrue(done.isEmpty());
    }

    /** Variante y élite a la vez: un solo turno. */
    @Test
    void theBudgetIsShared() {
        elite("calm");
        Set<UUID> variants = new java.util.HashSet<>(Set.of(zombie.entity.getUniqueId()));
        for (int i = 0; i < 60; i++) {
            variants.add(UUID.randomUUID());
        }
        when(w.variants.loaded()).thenReturn(variants);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            ticker.run();
            bukkit.verify(() -> Bukkit.getEntity(any(UUID.class)), times(40));
            ticker.run();
            bukkit.verify(() -> Bukkit.getEntity(zombie.entity.getUniqueId()), org.mockito.Mockito.atMost(2));
        }
    }

    /** La que va a por un jugador no espera turno detrás de las demás. */
    @Test
    void theOneChasingAPlayerGoesFirst() {
        elite("blinking");
        EntityTargetLivingEntityEvent event = mock(EntityTargetLivingEntityEvent.class);
        when(event.getEntity()).thenReturn(zombie.entity);
        when(event.getTarget()).thenReturn(player);
        combat.onTarget(event);
        for (int i = 0; i < 300; i++) {
            FakeMob<Zombie> other = w.zombie(20);
            w.applier.apply(other.entity, w.all("blinking"));
            w.runtime.track(other.entity);
        }
        tick();
        assertEquals(List.of("pulse"), done);
    }

    @Test
    void nothingIsKeptAfterDeath() {
        elite("volatile");
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(zombie.entity);
        when(death.getDrops()).thenReturn(new ArrayList<>());
        hooks.onDeath(death);
        combat.onDeath(death);
        combat.onDeath(death);
        assertEquals(List.of("boom"), done);

        when(zombie.entity.isDead()).thenReturn(true);
        EntityRemoveFromWorldEvent removed = mock(EntityRemoveFromWorldEvent.class);
        when(removed.getEntity()).thenReturn(zombie.entity);
        hooks.onRemove(removed);
        w.runtime.onRemove(removed);
        assertTrue(w.runtime.loaded().isEmpty());
        w.runtime.track(zombie.entity);
        combat.onDeath(death);
        assertEquals(List.of("boom", "boom"), done, "su espera se olvidó con ella");
    }

    @Test
    void noEliteNoCost() {
        zombie = w.zombie(20);
        w.runtime.track(zombie.entity);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            ticker.run();
            bukkit.verifyNoInteractions();
        }
        assertEquals(10, hit(zombie.entity, player, DamageCause.ENTITY_ATTACK).getDamage());
        verify(difficulty, never()).damage(any());
    }

}
