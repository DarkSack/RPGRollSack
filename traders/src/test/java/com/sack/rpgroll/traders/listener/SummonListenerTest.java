package com.sack.rpgroll.traders.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Spawns;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

class SummonListenerTest {

    final TraderRegistry registry = new TraderRegistry(() -> List.of(Spawns.trader("genio",
            "type: SUMMONED, y-max: 100, summon: {item: emerald, cooldown: 1h}")), List::of,
            List::of, Logger.getAnonymousLogger());
    final TraderSpawnService spawns = mock(TraderSpawnService.class);
    final LangManager lang = mock(LangManager.class);
    final MutableClock clock = new MutableClock();
    final Player player = mock(Player.class);
    final Block ground = mock(Block.class);
    final Block feet = mock(Block.class);
    final ItemStack emeralds = Stacks.plain(Material.EMERALD, 3);
    boolean refuses;
    final SummonListener listener =
            new SummonListener(spawns, registry, new ItemMatcher(new ItemFactory()), (p, trader) -> refuses,
                    lang, clock);

    @BeforeEach
    void setUp() {
        registry.reload();
        World world = mock(World.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(ground.getRelative(BlockFace.UP)).thenReturn(feet);
        when(feet.getRelative(BlockFace.UP)).thenReturn(feet);
        when(feet.isPassable()).thenReturn(true);
        when(feet.getWorld()).thenReturn(world);
        when(feet.getY()).thenReturn(64);
        when(spawns.allowedFor(any(), any())).thenReturn(true);
        appears(true);
    }

    void appears(boolean yes) {
        when(spawns.summon(any(), any())).thenReturn(yes
                ? Optional.of(new TraderInstance(UUID.randomUUID(), "genio", "world", 0, 64, 0, 0, 0, 1))
                : Optional.empty());
    }

    PlayerInteractEvent use(ItemStack item) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getItem()).thenReturn(item);
        when(e.getClickedBlock()).thenReturn(ground);
        when(e.getPlayer()).thenReturn(player);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        listener.onUse(e);
        return e;
    }

    @Test
    void summonConsumesOneOnlyIfItAppears() {
        appears(false);
        verify(use(emeralds)).setCancelled(true);
        assertEquals(3, emeralds.getAmount());
        appears(true);
        use(emeralds);
        assertEquals(2, emeralds.getAmount());
    }

    @Test
    void conditionsThatFailConsumeNothing() {
        when(feet.getY()).thenReturn(120);
        use(emeralds);
        when(feet.getY()).thenReturn(64);
        when(spawns.allowedFor(any(), any())).thenReturn(false);
        use(emeralds);
        verify(spawns, never()).summon(any(), any());
        assertEquals(3, emeralds.getAmount());
    }

    /** Vendría, se negaría a comerciar y el ítem ya estaría gastado. */
    @Test
    void whoRefusesToTradeDoesNotCome() {
        refuses = true;
        verify(use(emeralds)).setCancelled(true);
        verify(spawns, never()).summon(any(), any());
        assertEquals(3, emeralds.getAmount());
        refuses = false;
        use(emeralds);
        assertEquals(2, emeralds.getAmount());
    }

    @Test
    void twiceInARowIsOnCooldown() {
        use(emeralds);
        use(emeralds);
        assertEquals(2, emeralds.getAmount());
        verify(lang).send(player, "trader.summon_cooldown", "trader", "genio", "minutes", 60L);
        clock.advance(Duration.ofHours(1));
        use(emeralds);
        verify(spawns, times(2)).summon(any(), any());
    }

    @Test
    void creativeDoesNotConsume() {
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        use(emeralds);
        assertEquals(3, emeralds.getAmount());
    }

    @Test
    void otherItemsAndChestsWorkAsAlways() {
        verify(use(Stacks.plain(Material.DIRT, 1)), never()).setCancelled(true);
        Chest chest = mock(Chest.class);
        when(ground.getState(false)).thenReturn(chest);
        verify(use(emeralds), never()).setCancelled(true);
        verify(spawns, never()).summon(any(), any());
    }
}
