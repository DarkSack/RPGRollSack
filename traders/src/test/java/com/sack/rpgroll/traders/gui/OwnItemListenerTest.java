package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.listener.OwnItemListener;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

/** Clic derecho con un objeto propio en la mano. Está en este paquete por Screen. */
class OwnItemListenerTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);
    /** Siempre el menor: el primer premio y la cantidad mínima. */
    final OwnItemListener listener = new OwnItemListener(screen.services, new Random() {
        @Override
        public int nextInt(int bound) {
            return 0;
        }

        @Override
        public int nextInt(int origin, int bound) {
            return origin;
        }
    });
    Block block;
    Event.Result result = Event.Result.DEFAULT;

    OwnItemListenerTest() {
        screen.own = Settings.items("""
                items:
                  bolsa: { kind: BAG, material: RABBIT_HIDE, rolls: 2, loot: [{ item: "otro:nada" }, { item: bread, min: 3, max: 5 }] }
                  vacia: { kind: BAG, material: RABBIT_HIDE, loot: [{ item: "otro:nada" }] }
                  mapa: { kind: COMPASS, material: COMPASS, rarities: [rare] }
                  catalogo: { kind: CATALOG, material: BOOK }
                  moneda: { kind: PLAIN, material: GOLD_NUGGET }
                """);
        when(screen.player.getGameMode()).thenReturn(GameMode.SURVIVAL);
    }

    PlayerInteractEvent use(ItemStack item) {
        screen.bag[0] = item;
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(block == null ? Action.RIGHT_CLICK_AIR : Action.RIGHT_CLICK_BLOCK);
        when(e.getClickedBlock()).thenReturn(block);
        when(e.getItem()).thenReturn(item);
        when(e.getPlayer()).thenReturn(screen.player);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.useItemInHand()).thenReturn(result);
        screen.withServer(() -> listener.onUse(e));
        return e;
    }

    String carried() {
        return Arrays.stream(screen.bag).filter(Objects::nonNull).filter(s -> s.getAmount() > 0).map(Stacks::describe)
                .collect(Collectors.joining(" "));
    }

    static ItemStack bag(int amount) {
        return Stacks.own(Material.RABBIT_HIDE, "bolsa", amount);
    }

    @Test
    void theBagGivesItsRollsAndSpendsOne() {
        verify(use(bag(3))).setCancelled(true);
        assertEquals("traders:bolsax2 BREAD|null|nullx3 BREAD|null|nullx3", carried());
    }

    @Test
    void whatDoesNotFitGoesToTheMailbox() {
        Arrays.setAll(screen.bag, i -> Stacks.plain(Material.STONE, 64));
        use(bag(2));
        assertEquals(1, screen.bag[0].getAmount());
        assertEquals(1, screen.shop.store.mail.size());
        verify(screen.lang).send(screen.player, "outcome.mailed");
    }

    /** Solo premios de un módulo que no está: no se pierde la bolsa. */
    @Test
    void aBagWithNothingToGiveIsNotSpent() {
        ItemStack item = Stacks.own(Material.RABBIT_HIDE, "vacia", 1);
        use(item);
        assertEquals(1, item.getAmount());
        verify(screen.lang).send(screen.player, "item.bag_empty");
    }

    @Test
    void creativeSpendsNothing() {
        when(screen.player.getGameMode()).thenReturn(GameMode.CREATIVE);
        ItemStack item = bag(1);
        use(item);
        assertEquals(1, item.getAmount());
    }

    static ItemStack map(int amount, CompassMeta meta) {
        ItemStack s = Stacks.own(Material.COMPASS, "mapa", amount);
        Stacks.meta(s, meta);
        return s;
    }

    @Test
    void theMapPointsToTheRareOne() {
        CompassMeta meta = mock(CompassMeta.class);
        ItemStack maps = map(2, meta);
        use(maps);
        verify(screen.lang).send(screen.player, "item.map_none");
        assertEquals(2, maps.getAmount());

        when(screen.spawns.nearest(any(), any(java.util.Set.class))).thenReturn(Optional.of(new TraderInstance(
                UUID.randomUUID(), "farmer", "world", 10, 64, -20, 0, 0, System.currentTimeMillis() + 600_000)));
        use(maps);
        verify(meta).setLodestone(any());
        verify(meta).setLodestoneTracked(false);
        assertEquals(1, maps.getAmount());
        assertEquals("traders:mapax1 traders:mapax1", carried());

        when(meta.hasLodestone()).thenReturn(true);
        clearInvocations(meta);
        verify(use(maps)).setCancelled(true); // ni lo ata a una piedra imán
        verify(meta, never()).setLodestone(any());
        assertEquals(1, maps.getAmount());
    }

    @Test
    void theGuideOpensTheCatalogue() {
        ItemStack guide = Stacks.own(Material.BOOK, "catalogo", 1);
        use(guide);
        assertInstanceOf(CatalogMenu.class, screen.current());
        assertEquals(1, guide.getAmount());
    }

    @Test
    void thePaperOpensItsContractUntilItCloses() {
        ItemStack paper = Stacks.paper("saco_v");
        use(paper);
        verify(screen.lang).send(screen.player, "item.paper_closed");
        assertNull(screen.bag[0]);
        assertEquals(ContractOutcome.SUCCESS, screen.contracts.accept(Screen.ANA, screen.board("campo"), "saco_v"));
        use(paper);
        assertInstanceOf(ContractMenu.class, screen.current());
        assertEquals(paper, screen.bag[0]);
    }

    @Test
    void nothingWithTheRestNorWhereItIsForbidden() {
        verify(use(Stacks.own(Material.GOLD_NUGGET, "moneda", 1)), never()).setCancelled(true);
        verify(use(Stacks.plain(Material.RABBIT_HIDE, 1)), never()).setCancelled(true);
        block = mock(Block.class);
        Chest chest = mock(Chest.class);
        when(block.getState(false)).thenReturn(chest);
        ItemStack item = bag(1);
        verify(use(item), never()).setCancelled(true);
        block = null;
        result = Event.Result.DENY;
        use(item);
        assertEquals(1, item.getAmount());
    }
}
