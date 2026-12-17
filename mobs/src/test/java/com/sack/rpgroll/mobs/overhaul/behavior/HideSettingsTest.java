package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Cómo se esconde y qué tiene prohibido: lo dicen el rasgo y, clave a clave, la variante. */
class HideSettingsTest {

    private static final String AMBUSH = """
            id: ambush
            hide:
              on-blocks: [ANY]
              still: true
              silent: true
              burns-in-day: false
              invisible-seconds: 0
              animation: hide
              particle: FALLING_DUST
              particle-block: MOSS_BLOCK
              reveal: {distance: 4.0, sneaking-distance: 2.5, attack: true, animation: reveal}
              return-after: 10
            forbid: [BABY, RIDER, PICK_UP_ITEMS]
            """;

    private final TraitManager yaml = mock(TraitManager.class);
    private final TraitEngine engine = new TraitEngine(mock(VariantRuntime.class), mock(MobContextTags.class), yaml);

    private static YamlConfiguration config(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return config;
    }

    private static VariantDefinition variant(String rest) {
        return new VariantParser().parse(config("id: v\nentity: ZOMBIE\n" + rest));
    }

    private void trait(String text) {
        TraitDefinition trait = new TraitParser().parse(config(text));
        when(yaml.get(trait.id())).thenReturn(Optional.of(trait));
    }

    /** El creeper de las dunas, tal como está a la venta. */
    @Test
    void burrowReadsAsBefore() {
        HideSettings hide = new TraitParser().parse(config("""
                id: burrow
                hide: {on-blocks: ["#minecraft:sand", SANDSTONE], animation: burrow, particle: FALLING_DUST, particle-block: SAND}
                """)).hide();

        assertEquals(List.of("#minecraft:sand", "SANDSTONE"), hide.onBlocks());
        assertEquals("burrow", hide.animation());
        assertEquals(Particle.FALLING_DUST, hide.particle());
        assertEquals(Material.SAND, hide.particleBlock());
        assertEquals(2, hide.invisibleSeconds());
        assertEquals(3, hide.particleCount());
        assertEquals(0, hide.particleEverySeconds());
        assertFalse(hide.still() || hide.silent() || hide.needsModel() || hide.alignToBlock());
        assertTrue(hide.burnsInDay());
        assertNull(hide.reveal());
    }

    @Test
    void aVariantChangesOnlyTheKeysItWrites() {
        trait(AMBUSH);
        HideSettings hide = engine.hide(variant("""
                traits: [ambush]
                hide:
                  particle-block: GRAVEL
                  reveal: {distance: 6}
                """));

        assertEquals(Material.GRAVEL, hide.particleBlock());
        assertEquals(6, hide.reveal().distance());
        assertEquals(2.5, hide.reveal().sneakingDistance());
        assertEquals("reveal", hide.reveal().animation());
        assertEquals(Particle.FALLING_DUST, hide.particle());
        assertEquals(10, hide.returnAfter());
        assertTrue(hide.still());
    }

    @Test
    void aVariantCanHideWithoutATrait() {
        VariantDefinition variant = variant("hide: {on-blocks: [STONE], reveal: {distance: 3}}");
        assertEquals(3, engine.hide(variant).reveal().distance());
        assertTrue(engine.periodic(variant));
    }

    @Test
    void withoutHideThereIsNone() {
        assertNull(engine.hide(variant("family: zombie")));
    }

    @Test
    void anUnknownParticleSaysWhich() {
        String message = assertThrows(IllegalArgumentException.class,
                () -> variant("hide: {particle: PURPURINA}")).getMessage();
        assertTrue(message.contains("PURPURINA"), message);
    }

    @Test
    void forbidJoinsTraitAndVariant() {
        trait(AMBUSH);
        assertEquals(Set.of(Forbid.BABY, Forbid.RIDER, Forbid.PICK_UP_ITEMS, Forbid.BREAK_DOORS),
                engine.forbidden(variant("traits: [ambush]\nforbid: [break-doors]")));
    }

    @Test
    void allowRemovesAnInheritedOne() {
        trait(AMBUSH);
        assertEquals(Set.of(Forbid.RIDER, Forbid.PICK_UP_ITEMS),
                engine.forbidden(variant("traits: [ambush]\nallow: [BABY]")));
    }

    @Test
    void anUnknownForbidInAVariantIsAWarning() {
        VariantDefinition variant = variant("forbid: [VOLAR]");
        assertTrue(variant.warnings().stream().anyMatch(w -> w.contains("VOLAR")), variant.warnings().toString());
        assertEquals(Set.of(), engine.forbidden(variant));
    }

    @Test
    void anUnknownForbidInATraitSaysWhich() {
        String message = assertThrows(IllegalArgumentException.class,
                () -> new TraitParser().parse(config("{id: x, forbid: [VOLAR]}"))).getMessage();
        assertTrue(message.contains("VOLAR"), message);
    }

    @Test
    void animationsCanBeRenamed() {
        VariantDefinition variant = variant("model: {id: m, animations: {fuse: hinchar}}");
        assertEquals("hinchar", variant.rules().animation("fuse"));
        assertEquals("attack", variant.rules().animation("attack"));
        assertTrue(variant.rules().hideEquipment());
        assertFalse(variant("model: {id: m, hide-equipment: false}").rules().hideEquipment());
    }

    /** Una roca de bloque y medio taparía las partículas que cayeran en el centro. */
    @Test
    void theHintCanSpreadWider() {
        assertEquals(0.3, HideSettings.LEGACY.particleSpread());
        assertEquals(0.7, HideSettings.from(config("particle-spread: 0.7"), HideSettings.LEGACY, "v").particleSpread());
    }
}
