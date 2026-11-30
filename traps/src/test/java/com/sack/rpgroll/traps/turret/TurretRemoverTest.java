package com.sack.rpgroll.traps.turret;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.ammo.AmmoDefinition;
import com.sack.rpgroll.traps.ammo.AmmoItem;
import com.sack.rpgroll.traps.ammo.AmmoManager;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Quitar una torreta con /trapadmin turret remove: munición de vuelta y sin bloque suelto. */
class TurretRemoverTest {

    private static final UUID OWNER = UUID.randomUUID();

    private final Plugin plugin = mock(Plugin.class);
    private final PlacedTurretManager placed = mock(PlacedTurretManager.class);
    private final TurretManager turrets = mock(TurretManager.class);
    private final TurretEngine engine = mock(TurretEngine.class);
    private final AmmoManager ammo = mock(AmmoManager.class);
    private final LangManager lang = mock(LangManager.class);
    private final World world = mock(World.class);
    private final Block block = mock(Block.class);
    private final TurretRemover remover = new TurretRemover(plugin, placed, turrets, engine, ammo, lang);

    private boolean remove(UUID owner, Map<String, Integer> loaded, Material base, Material current) {
        PlacedTurret turret = new PlacedTurret("t1", "sentry", "world", 1, 2, 3, owner, loaded,
                new TurretTargeting(false, true, true, false), null, 0f, null);
        TurretDefinition definition = new TurretDefinition("sentry", "sentry", "", 12, true, true, 20, List.of(),
                null, null, null, base, 0, -1);
        when(placed.get("t1")).thenReturn(Optional.of(turret));
        when(placed.remove("t1")).thenReturn(true);
        when(turrets.get("sentry")).thenReturn(Optional.of(definition));
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(block.getType()).thenReturn(current);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);
            return remover.removeWithBlock("t1");
        }
    }

    @Test
    void returnsTheLoadedAmmoInStacks() {
        AmmoDefinition flask = mock(AmmoDefinition.class);
        Material icon = mock(Material.class);
        when(icon.getMaxStackSize()).thenReturn(64);
        when(flask.icon()).thenReturn(icon);
        when(ammo.get("flask")).thenReturn(Optional.of(flask));
        ItemStack full = mock(ItemStack.class);
        ItemStack rest = mock(ItemStack.class);

        try (MockedStatic<AmmoItem> items = mockStatic(AmmoItem.class)) {
            items.when(() -> AmmoItem.create(plugin, flask, lang, 64)).thenReturn(full);
            items.when(() -> AmmoItem.create(plugin, flask, lang, 6)).thenReturn(rest);

            assertTrue(remove(OWNER, Map.of("flask", 70), Material.BREWING_STAND, Material.BREWING_STAND));
        }

        verify(world).dropItemNaturally(any(), org.mockito.ArgumentMatchers.same(full));
        verify(world).dropItemNaturally(any(), org.mockito.ArgumentMatchers.same(rest));
    }

    @Test
    void removesTheBaseBlockAfterUnregistering() {
        assertTrue(remove(OWNER, Map.of(), Material.BREWING_STAND, Material.BREWING_STAND));

        InOrder order = inOrder(engine, placed, block);
        order.verify(engine).despawnVisual("t1");
        order.verify(placed).remove("t1");
        order.verify(block).setType(Material.AIR);
    }

    @Test
    void removesTheBaseBlockOfACommandPlacedTurretToo() {
        remove(null, Map.of(), Material.BREWING_STAND, Material.BREWING_STAND);

        verify(block).setType(Material.AIR);
    }

    @Test
    void leavesAnyOtherBlockAlone() {
        assertTrue(remove(OWNER, Map.of(), Material.BREWING_STAND, Material.CHEST));

        verify(block, never()).setType(any());
    }

    @Test
    void withoutBaseBlockOnlyAPlayersDispenserGoes() {
        remove(null, Map.of(), null, Material.DISPENSER);
        verify(block, never()).setType(any());

        remove(OWNER, Map.of(), null, Material.DISPENSER);
        verify(block).setType(Material.AIR);
    }

    @Test
    void unknownTurretChangesNothing() {
        when(placed.get("nope")).thenReturn(Optional.empty());

        assertFalse(remover.removeWithBlock("nope"));

        verify(engine, never()).despawnVisual(any());
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }

}
