package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Una original no es su base, y lo que se llevó de alguien no se pierde. */
class OriginalCareTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final OriginalCare care = new OriginalCare(runtime);
    private final ItemStack diamond = mock(ItemStack.class);
    private final ItemStack leather = mock(ItemStack.class);

    private VariantDefinition variant(String more) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: v, entity: FOX" + more + "}");
        VariantDefinition variant = new VariantParser().parse(yaml);
        when(runtime.variantOf(any())).thenReturn(Optional.of(variant));
        return variant;
    }

    /** Si se fuera al descargarse el chunk, se llevaría el diamante. */
    @Test
    void aThiefIsNotRemoved() throws Exception {
        Fox raccoon = mock(Fox.class);
        variant(", original: true");
        care.onPickup(new EntityPickupItemEvent(raccoon, mock(Item.class), 0));
        verify(raccoon).setPersistent(true);

        Fox vanillaVariant = mock(Fox.class);
        variant("");
        care.onPickup(new EntityPickupItemEvent(vanillaVariant, mock(Item.class), 0));
        verify(vanillaVariant, never()).setPersistent(true);
    }

    private static YamlConfiguration table() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: t}");
        return yaml;
    }

    private List<ItemStack> deathDrops(String more) throws Exception {
        variant(more);
        when(diamond.isSimilar(diamond)).thenReturn(true);
        EntityEquipment equipment = mock(EntityEquipment.class);
        when(equipment.getItem(EquipmentSlot.HAND)).thenReturn(diamond);
        LootTableManager tables = mock(LootTableManager.class);
        when(tables.get("t")).thenReturn(Optional.of(new LootTableParser().parse(table())));
        Fox raccoon = mock(Fox.class);
        when(raccoon.getUniqueId()).thenReturn(UUID.randomUUID());
        when(raccoon.canUseEquipmentSlot(any())).thenReturn(true);
        when(raccoon.getEquipment()).thenReturn(equipment);
        List<ItemStack> drops = new ArrayList<>(List.of(leather, diamond));
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(raccoon);
        when(event.getDrops()).thenReturn(drops);
        new VariantHooks(runtime, mock(BehaviorManager.class), tables, mock(ActionRegistry.class), mock(MobConditionEvaluator.class), null).onDeath(event);
        return drops;
    }

    /** Sin tabla de botín tampoco suelta el de su base. */
    @Test
    void whatItPickedUpIsNotLost() throws Exception {
        assertEquals(List.of(diamond), deathDrops(", original: true"));
    }

    /** Como hasta ahora: {@code replace-vanilla-loot} de las demás quita también su equipo. */
    @Test
    void othersKeepReplacingEverything() throws Exception {
        assertEquals(List.of(), deathDrops(", loot-table: t, replace-vanilla-loot: true"));
    }
}
