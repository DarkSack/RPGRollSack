package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.crates.core.CrateAction;
import com.sack.rpgroll.crates.core.CrateReward;
import com.sack.rpgroll.crates.core.ItemMaterials;

import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

class ChatFormatsTest {

    private MockedStatic<ItemMaterials> materials;

    /** Saber si un material es un ítem necesita el servidor; aquí basta con unos pocos. */
    @BeforeEach
    void knownItems() {
        materials = mockStatic(ItemMaterials.class);
        materials.when(() -> ItemMaterials.named(anyString())).thenAnswer(call -> {
            Material material = Material.getMaterial(call.<String>getArgument(0).trim().toUpperCase());
            return material == Material.EMERALD || material == Material.DIAMOND ? material : null;
        });
    }

    @AfterEach
    void close() {
        materials.close();
    }

    @Test
    void aRewardGivesItsItem() {
        CrateReward reward = ChatFormats.reward("gemas; &bGemas ;emerald;2,5;DIAMOND, 5");

        assertEquals("gemas", reward.id());
        assertEquals("&bGemas", reward.displayName());
        assertEquals(Material.EMERALD, reward.icon());
        assertEquals(2.5, reward.weight());
        assertEquals(List.of(new CrateAction(CrateAction.CrateActionType.GIVE_ITEM, "DIAMOND,5")), reward.actions());
        assertEquals("EMERALD,1", ChatFormats.reward("a;b;EMERALD;1;EMERALD").actions().get(0).value());
    }

    /** Antes un peso de 0 rompía la respuesta y un premio mal escrito se guardaba: la caja gastaba la llave para nada. */
    @Test
    void whatWouldNotWorkIsRejectedWithItsMessage() {
        assertInvalid("editor.invalid_format", "a;b;EMERALD;1");
        assertInvalid("editor.invalid_format", "a;b;EMERALD;1;EMERALD,1;más");
        assertInvalid("editor.invalid_format", " ;b;EMERALD;1;EMERALD,1");
        assertInvalid("editor.invalid_icon_material", "a;b;WATER;1;EMERALD,1");
        for (String weight : List.of("0", "-1", "NaN", "Infinity", "mucho", "")) {
            assertInvalid("editor.invalid_weight", "a;b;EMERALD;" + weight + ";EMERALD,1");
        }
        for (String prize : List.of("WATER,1", "EMERALD,0", "EMERALD,-3", "EMERALD,6401", "EMERALD,x", "EMERALD,1,2")) {
            assertInvalid("editor.invalid_prize", "a;b;EMERALD;1;" + prize);
        }
    }

    @Test
    void anIdIsAFileNameThatLoads() {
        assertEquals("caja_épica-2", ChatFormats.id(" Caja Épica-2 "));
        for (String id : List.of("", "_oculta", "../fuera", "a/b", "a.b", "a:b")) {
            assertEquals("browser.invalid_id",
                    assertThrows(ChatFormats.Invalid.class, () -> ChatFormats.id(id), id).getMessage());
        }
    }

    private static void assertInvalid(String key, String line) {
        assertEquals(key, assertThrows(ChatFormats.Invalid.class, () -> ChatFormats.reward(line), line).getMessage(),
                line);
    }
}
