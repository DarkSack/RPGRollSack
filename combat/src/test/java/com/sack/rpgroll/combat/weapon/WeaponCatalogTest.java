package com.sack.rpgroll.combat.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.config.WeaponParser;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.model.Moveset;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class WeaponCatalogTest {

    private final List<String> warnings = new ArrayList<>();
    private WeaponCatalog catalog;

    private static WeaponDef weapon(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new WeaponParser().parse(config);
    }

    private static Moveset family(String id) {
        return new Moveset(id, id, false, 12,
                List.of(AttackDef.builder("a", HitShape.arc(3, 90, 1.5)).windup(4).recovery(10).build()),
                List.of(), Map.of(), null);
    }

    @BeforeEach
    void load() throws Exception {
        catalog = new WeaponCatalog();
        catalog.load(List.of(family("sword"), family("spear")), List.of(
                weapon("id: vanilla_sword\nfamily: sword\nmaterials: [IRON_SWORD, DIAMOND_SWORD]"),
                weapon("id: moon\nfamily: spear\nitems: [jade_lanza_media_luna]\nreach: 1.2\nspeed: 0.5"),
                weapon("id: iron_spear\nfamily: spear\nitem: { material: IRON_SWORD, damage: 7, speed: 1.1 }"),
                weapon("id: lost\nfamily: nope\nmaterials: [IRON_AXE]")), warnings::add);
    }

    private String find(String mark, String item, Material material) {
        return catalog.find(mark, item, material).map(w -> w.def().id()).orElse(null);
    }

    @Test
    void ownMarkWinsThenItemsIdThenMaterial() {
        assertEquals("iron_spear", find("iron_spear", "jade_lanza_media_luna", Material.IRON_SWORD));
        assertEquals("moon", find(null, "jade_lanza_media_luna", Material.DIAMOND_SWORD));
        assertEquals("vanilla_sword", find(null, null, Material.DIAMOND_SWORD));
        assertEquals("vanilla_sword", find(null, "item_sin_familia", Material.IRON_SWORD));
        assertEquals(null, find(null, null, Material.STICK));
    }

    @Test
    void weaponOfAnUnknownFamilyIsSkippedWithAWarning() {
        assertEquals(null, find(null, null, Material.IRON_AXE));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("lost") && w.contains("nope")), warnings.toString());
    }

    @Test
    void weaponAdjustsReachAndSpeedOfItsAttacks() {
        Weapon moon = catalog.find(null, "jade_lanza_media_luna", null).orElseThrow();
        AttackDef tuned = moon.tune(moon.family().light().getFirst());
        assertEquals(3.6, tuned.shape().reach(), 1e-9);
        assertEquals(8, tuned.windup());
        assertEquals(20, tuned.recovery());
    }

    @Test
    void twoWeaponsClaimingTheSameItemWarnAndTheFirstWins() throws Exception {
        catalog.load(List.of(family("sword"), family("spear")), List.of(
                weapon("id: one\nfamily: sword\nmaterials: [IRON_SWORD]"),
                weapon("id: two\nfamily: spear\nmaterials: [IRON_SWORD]")), warnings::add);
        assertEquals("one", find(null, null, Material.IRON_SWORD));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("two") && w.contains("IRON_SWORD")));
    }

    @Test
    void recognisesMagicCatalystsAfterItemsAndBeforeMaterial() throws Exception {
        catalog.load(List.of(family("sword"), family("staff")), List.of(
                weapon("{ id: vanilla_rod, family: sword, materials: [BLAZE_ROD] }"),
                weapon("{ id: staffs, family: staff, catalysts: [ember_staff] }")), warnings::add);
        assertEquals("staffs", catalog.find(null, null, "ember_staff", Material.BLAZE_ROD).map(w -> w.def().id())
                .orElse(null));
        assertEquals("vanilla_rod", catalog.find(null, null, "apprentice_wand", Material.BLAZE_ROD)
                .map(w -> w.def().id()).orElse(null));
    }

    @Test
    void parserRejectsWhatCannotWork() {
        assertThrows(IllegalArgumentException.class, () -> weapon("id: x\nfamily: sword"), "sin nada que la reconozca");
        assertThrows(IllegalArgumentException.class, () -> weapon("id: x\nmaterials: [IRON_SWORD]"));
        assertThrows(IllegalArgumentException.class, () -> weapon("id: x\nfamily: s\nmaterials: [NO_EXISTE]"));
        assertThrows(IllegalArgumentException.class,
                () -> weapon("id: x\nfamily: s\nmaterials: [IRON_SWORD]\nspeed: 0"));
    }

    @Test
    void aSpecialWeaponChangesItsFamilyAttacks() throws Exception {
        catalog.load(List.of(family("sword")), List.of(weapon("""
                id: fire_sword
                family: sword
                item: { material: IRON_SWORD }
                attacks:
                  technique: { shape: arc, angle: 180, cooldown: 160, on-hit: [ { effect: burning } ] }
                """), weapon("{ id: plain, family: sword, materials: [IRON_SWORD] }")), warnings::add);
        var fire = catalog.get("fire_sword").orElseThrow().family();
        assertEquals(160, fire.special().get(AttackKind.TECHNIQUE).cooldown());
        assertEquals("sword", fire.id(), "sigue siendo la misma familia para la maestría");
        assertTrue(catalog.get("plain").orElseThrow().family().special().isEmpty());
    }

    @Test
    void rejectsAnAttackKindThatDoesNotExist() {
        assertThrows(IllegalArgumentException.class,
                () -> weapon("{ id: x, family: sword, materials: [STICK], attacks: { finisher: { shape: arc } } }"));
    }
}
