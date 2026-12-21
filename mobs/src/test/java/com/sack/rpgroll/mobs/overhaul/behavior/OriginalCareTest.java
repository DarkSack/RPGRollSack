package com.sack.rpgroll.mobs.overhaul.behavior;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Sheep;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.EventPriority;
import org.bukkit.event.EventHandler;
import org.bukkit.entity.Player;
import org.bukkit.Material;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Una original no es su base, y lo que se llevó de alguien no se pierde. */
class OriginalCareTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final OriginalCare care = new OriginalCare(runtime);
    private final Player player = mock(Player.class);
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

    private PlayerInteractEntityEvent click(Fox animal, Material held, EquipmentSlot slot) {
        PlayerInventory inventory = mock(PlayerInventory.class);
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(held);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getItemInMainHand()).thenReturn(item);
        PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(player, animal, slot);
        care.onClick(event);
        return event;
    }

    /** Antes que Ranching o el juego: ni la ordeñan, ni la doman, ni la hacen suya. */
    @Test
    void theClickNeverReachesItsBase() throws Exception {
        variant(", original: true");
        Fox raccoon = mock(Fox.class);
        assertTrue(click(raccoon, Material.BUCKET, EquipmentSlot.HAND).isCancelled());
        assertTrue(click(raccoon, Material.NAME_TAG, EquipmentSlot.OFF_HAND).isCancelled());
        assertEquals(EventPriority.LOWEST, OriginalCare.class.getMethod("onClick", PlayerInteractEntityEvent.class)
                .getAnnotation(EventHandler.class).priority());
    }

    /** Los resuelve ModelClicks, después de los plugins de terrenos. */
    @Test
    void nameAndLeashGoOn() throws Exception {
        variant(", original: true");
        Fox raccoon = mock(Fox.class);
        assertFalse(click(raccoon, Material.NAME_TAG, EquipmentSlot.HAND).isCancelled());
        assertFalse(click(raccoon, Material.LEAD, EquipmentSlot.HAND).isCancelled());
        when(raccoon.isLeashed()).thenReturn(true);
        when(raccoon.getLeashHolder()).thenReturn(mock(Player.class));
        assertTrue(click(raccoon, Material.AIR, EquipmentSlot.HAND).isCancelled());
        when(raccoon.getLeashHolder()).thenReturn(player);
        assertFalse(click(raccoon, Material.AIR, EquipmentSlot.HAND).isCancelled());
    }

    @Test
    void othersAreLeftAlone() throws Exception {
        variant("");
        assertFalse(click(mock(Fox.class), Material.BUCKET, EquipmentSlot.HAND).isCancelled());
    }

    @Test
    void isNotTamedBredNorMounted() throws Exception {
        Fox raccoon = mock(Fox.class);
        EntityTameEvent tame = mock(EntityTameEvent.class);
        when(tame.getEntity()).thenReturn(raccoon);
        EntityBreedEvent breed = mock(EntityBreedEvent.class);
        when(breed.getMother()).thenReturn(raccoon);
        EntityMountEvent mount = mock(EntityMountEvent.class);
        when(mount.getMount()).thenReturn(raccoon);

        variant("");
        care.onTame(tame);
        care.onBreed(breed);
        care.onMount(mount);
        verify(tame, never()).setCancelled(true);
        verify(breed, never()).setCancelled(true);
        verify(mount, never()).setCancelled(true);

        variant(", original: true");
        care.onTame(tame);
        care.onBreed(breed);
        care.onMount(mount);
        verify(tame).setCancelled(true);
        verify(breed).setCancelled(true);
        verify(mount).setCancelled(true);
    }

    private boolean hunts(Sheep prey) {
        EntityTargetLivingEntityEvent event = new EntityTargetLivingEntityEvent(mock(Wolf.class), prey,
                EntityTargetEvent.TargetReason.CLOSEST_ENTITY);
        care.onTarget(event);
        return !event.isCancelled();
    }

    /** Caza lo salvaje. Lo que tiene nombre, correa o es de Ranching, es de alguien. */
    @Test
    void thePumaLeavesFarmsAlone() throws Exception {
        PersistentDataContainer wild = mock(PersistentDataContainer.class);
        PersistentDataContainer farm = mock(PersistentDataContainer.class);
        when(farm.has(new NamespacedKey("rpgrollranching", "tracked"))).thenReturn(true);
        Sheep prey = mock(Sheep.class);
        when(prey.getPersistentDataContainer()).thenReturn(wild);
        Sheep ranched = mock(Sheep.class);
        when(ranched.getPersistentDataContainer()).thenReturn(farm);
        Sheep named = mock(Sheep.class);
        when(named.getPersistentDataContainer()).thenReturn(wild);
        when(named.customName()).thenReturn(Component.text("Dolly"));
        Sheep leashed = mock(Sheep.class);
        when(leashed.getPersistentDataContainer()).thenReturn(wild);
        when(leashed.isLeashed()).thenReturn(true);

        variant(", original: true");
        assertTrue(hunts(prey));
        assertFalse(hunts(ranched));
        assertFalse(hunts(named));
        assertFalse(hunts(leashed));

        variant("");
        assertTrue(hunts(named), "un lobo con variante caza como siempre");
    }
}
