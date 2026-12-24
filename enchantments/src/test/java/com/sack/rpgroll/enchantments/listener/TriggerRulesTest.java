package com.sack.rpgroll.enchantments.listener;

import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantEffect;
import com.sack.rpgroll.enchantments.core.EnchantEffectType;
import com.sack.rpgroll.enchantments.core.Trigger;

import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TriggerRulesTest {

    private static final CustomEnchantment PLAIN = new CustomEnchantment("a", "A", null, null, null, 1, null, null,
            null, null, 100, List.of(new EnchantEffect(EnchantEffectType.HEAL, Map.of())));

    private static boolean works(EquipmentSlot natural, EquipmentSlot slot, Trigger trigger) {
        return EnchantmentTriggerListener.works(PLAIN, natural, slot, trigger);
    }

    @Test
    void armorOnlyCountsWornAndWeaponsOnlyInTheMainHand() {
        assertTrue(works(EquipmentSlot.CHEST, EquipmentSlot.CHEST, Trigger.ENTITY_DAMAGE));
        assertFalse(works(EquipmentSlot.CHEST, EquipmentSlot.HAND, Trigger.ENTITY_DAMAGE));
        assertTrue(works(EquipmentSlot.HAND, EquipmentSlot.HAND, Trigger.PLAYER_ATTACK));
        assertFalse(works(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, Trigger.PLAYER_ATTACK));
    }

    @Test
    void shieldsWorkInEitherHandAndRepairingWorksAnywhere() {
        assertTrue(works(EquipmentSlot.OFF_HAND, EquipmentSlot.OFF_HAND, Trigger.SHIELD_BLOCK));
        assertTrue(works(EquipmentSlot.OFF_HAND, EquipmentSlot.HAND, Trigger.SHIELD_BLOCK));
        assertTrue(works(EquipmentSlot.CHEST, EquipmentSlot.HAND, Trigger.EXP_PICKUP));
    }

    @Test
    void slotsInTheFileWin() {
        CustomEnchantment off = PLAIN.withExtras(
                new CustomEnchantment.Extras(null, null, null, Set.of(EquipmentSlot.OFF_HAND), null));
        assertTrue(EnchantmentTriggerListener.works(off, EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
                Trigger.PLAYER_ATTACK));
        assertFalse(EnchantmentTriggerListener.works(off, EquipmentSlot.HAND, EquipmentSlot.HAND,
                Trigger.PLAYER_ATTACK));
    }

    @Test
    void anvilAddsUpLikeVanillaAndNeverLowersALevel() {
        assertEquals(4, AnvilEnchantListener.merged(3, 3, 5));
        assertEquals(5, AnvilEnchantListener.merged(5, 5, 5));
        assertEquals(5, AnvilEnchantListener.merged(5, 1, 5));
        assertEquals(8, AnvilEnchantListener.merged(5, 8, 5), "un nivel del Súper encantador no se recorta");
    }

}
