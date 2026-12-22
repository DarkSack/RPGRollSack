package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRules;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import org.mockito.MockedStatic;
import java.util.Map;
import org.bukkit.entity.EntityType;
import org.bukkit.World;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Un rasgo es un archivo de {@code traits/} o código de otro plugin; aquí no hay ninguno fijo. */
class TraitsTest {

    private final TraitManager yaml = mock(TraitManager.class);
    private final MobContextTags tags = mock(MobContextTags.class);
    private final TraitEngine engine = new TraitEngine(mock(VariantRuntime.class), tags, yaml);

    private static TraitDefinition parse(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return new TraitParser().parse(config);
    }

    private VariantDefinition variantWith(String... traits) {
        VariantDefinition variant = mock(VariantDefinition.class);
        when(variant.id()).thenReturn("prueba");
        when(variant.traits()).thenReturn(List.of(traits));
        when(variant.rules()).thenReturn(VariantRules.NONE);
        return variant;
    }

    private void file(String text) {
        TraitDefinition trait = parse(text);
        when(yaml.get(trait.id())).thenReturn(Optional.of(trait));
    }

    private static EntityDamageEvent damage(DamageCause cause) {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getCause()).thenReturn(cause);
        return event;
    }

    @Test
    void aNewFileIsANewTrait() {
        file("{id: Piel_De_Cactus, immune-to: [contact, THORNS]}");
        EntityDamageEvent contact = damage(DamageCause.CONTACT);
        EntityDamageEvent fall = damage(DamageCause.FALL);

        VariantDefinition variant = variantWith("PIEL_DE_CACTUS");
        engine.onDamaged(mock(Zombie.class), variant, contact);
        engine.onDamaged(mock(Zombie.class), variant, fall);

        verify(contact).setCancelled(true);
        verify(fall, never()).setCancelled(true);
    }

    @Test
    void anUnknownDamageCauseSaysWhich() {
        String message = assertThrows(IllegalArgumentException.class,
                () -> parse("{id: x, immune-to: [FUEGO]}")).getMessage();
        assertTrue(message.contains("FUEGO"), message);
    }

    @Test
    void anotherPluginAddsATraitInCode() {
        LivingEntity[] seen = new LivingEntity[1];
        engine.register("Aullido", new TraitReactions() {
            @Override
            public void onTick(LivingEntity entity, VariantDefinition variant) {
                seen[0] = entity;
            }
        });

        VariantDefinition variant = variantWith("aullido");
        Zombie zombie = mock(Zombie.class);
        assertTrue(engine.periodic(variant));
        engine.onTick(zombie, variant);

        assertEquals(zombie, seen[0]);
    }

    @Test
    void knownIdsJoinFilesAndCode() {
        TraitDefinition fire = parse("{id: fire_immune}");
        when(yaml.getAll()).thenReturn(List.of(fire));
        engine.register("aullido", TraitReactions.NONE);
        assertEquals(Set.of("fire_immune", "aullido"), engine.ids());
    }

    @Test
    void anUnknownTraitDoesNothing() {
        VariantDefinition variant = variantWith("flying_cheese");
        when(yaml.get("flying_cheese")).thenReturn(Optional.empty());
        assertFalse(engine.periodic(variant));
        engine.onTick(mock(Zombie.class), variant);
    }

    @Test
    void onlyTraitsThatNeedTheTickerUseIt() {
        assertTrue(parse("{id: a, trail: {particle: FLAME}}").periodic());
        assertTrue(parse("{id: a, fuse-sound: {sound: entity.creeper.primed}}").periodic());
        assertFalse(parse("{id: a, effects: [FIRE_RESISTANCE], reflect-projectiles: 0.2}").periodic());
    }

    /** Escondido pide su animación de modelo, y deja de pedirla al fijar objetivo o salir de su bloque. */
    @Test
    void hidingAsksForItsAnimation() {
        file("{id: burrow, hide: {on-blocks: [SOUL_SAND], animation: burrow}}");
        VariantDefinition variant = variantWith("burrow");

        Zombie zombie = mock(Zombie.class);
        Location at = mock(Location.class);
        Block feet = mock(Block.class);
        Block below = mock(Block.class);
        when(zombie.getLocation()).thenReturn(at);
        when(at.getBlock()).thenReturn(feet);
        when(feet.getRelative(anyInt(), anyInt(), anyInt())).thenReturn(below);

        when(below.getType()).thenReturn(Material.SOUL_SAND);
        assertEquals("burrow", engine.animation(zombie, variant));

        when(below.getType()).thenReturn(Material.STONE);
        assertNull(engine.animation(zombie, variant));

        when(below.getType()).thenReturn(Material.SOUL_SAND);
        Creeper target = mock(Creeper.class);
        when(zombie.getTarget()).thenReturn(target);
        assertNull(engine.animation(zombie, variant));
    }

    /** El ticker pasa cada 10 ticks: cura una vez por segundo, no en cada pasada. */
    @Test
    void regenOncePerSecond() {
        int heals = 0;
        for (int tick = 7; tick < 207; tick += 10) {
            heals += YamlTrait.regenDue(tick) ? 1 : 0;
        }
        assertEquals(10, heals);
    }

    /** Los números que estaban en el código siguen valiendo si el archivo no los escribe. */
    @Test
    void blinkAndLeapKeepTheOldDefaults() {
        TraitDefinition before = parse("{id: a, blink: {min-distance: 4}, leap: {height: 0.5}}");
        assertEquals(20, before.blink().particleCount());
        assertEquals(8, before.blink().tries());
        assertEquals(2, before.leap().minDistance());

        TraitDefinition written = parse("{id: a, blink: {particle-count: 5, tries: 3}, leap: {min-distance: 6}}");
        assertEquals(5, written.blink().particleCount());
        assertEquals(3, written.blink().tries());
        assertEquals(6, written.leap().minDistance());
    }

    /** @return vida tras {@code seconds} segundos, partiendo de 5 y con un golpe al principio */
    private double healedAfterAHit(String regen, int seconds) {
        file("{id: r, regen: " + regen + "}");
        VariantDefinition variant = variantWith("r");
        FakeMob<Zombie> zombie = new FakeMob<>(Zombie.class, EntityType.ZOMBIE, mock(World.class),
                Map.of("max_health", 20.0));
        zombie.health = 5;
        int[] ticks = {0};
        when(zombie.entity.getTicksLived()).thenAnswer(call -> ticks[0]);
        try (MockedStatic<VariantApplier> attributes = FakeMob.attributes()) {
            engine.onDamaged(zombie.entity, variant, damage(DamageCause.ENTITY_ATTACK));
            for (; ticks[0] < seconds * 20; ticks[0] += 10) {
                engine.onTick(zombie.entity, variant);
            }
        }
        return zombie.health;
    }

    @Test
    void regenWaitsAfterAHit() {
        assertEquals(5, healedAfterAHit("{health-per-second: 1, after-damage-seconds: 5}", 5));
        assertEquals(8, healedAfterAHit("{health-per-second: 1, after-damage-seconds: 5}", 8));
    }

    @Test
    void regenWithoutTheKeyIsLikeBefore() {
        assertEquals(10, healedAfterAHit("{health-per-second: 1}", 5));
    }
}
