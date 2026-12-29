package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.index.Withdraw.Result;
import com.sack.rpgroll.utilities.index.Withdraw.Why;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Sacar de los cofres cargados al inventario de quien usa el menú. */
class WithdrawTest extends IndexerFixture {
    final BlockPos near = at(1, 1, 0);
    final BlockPos far = at(2, 1, 0);
    final Set<BlockPos> closed = new HashSet<>();
    final AuditLog audit = mock(AuditLog.class);
    final List<String> saved = new ArrayList<>();
    final PlayerSaves saves = new PlayerSaves(() -> saved.add("cofres"), audit, STACKS::kind);
    final Withdraw withdraw = new Withdraw(nets, chests, rights((p, at) -> !closed.contains(at)), STACKS, STACKS::kind, audit, saves);
    final ItemStack[] mine = new ItemStack[36];
    final Player player = player("Sack", mine);

    @BeforeEach void pipes() {
        put(PIPE, at(1, 0, 0));
        put(PIPE, at(2, 0, 0));
    }

    private Player player(String name, ItemStack[] slots) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn(name);
        when(p.isConnected()).thenReturn(true);
        doAnswer(i -> saved.add(name)).when(p).saveData();
        return p;
    }

    private Result take(Material m, int n, BlockPos... from) { return withdraw.take(player, indexer, List.of(from), of(m, 1), n); }

    private int has(Material m) {
        int n = 0;
        for (ItemStack s : mine) if (!STACKS.empty(s) && STACKS.kind(s).equals(m.name())) n += s.getAmount();
        return n;
    }

    private void box(BlockPos p, ItemStack... has) {
        chest(p, has);
        nets.forget();
    }

    @Test void oneAStackOrAll() {
        box(near, of(STONE, 64), of(DIRT, 3), of(STONE, 64));
        box(far, of(STONE, 64));
        assertEquals(new Result(1, Why.OK), take(STONE, 1, near, far));
        assertEquals(new Result(64, Why.OK), take(STONE, 64, near, far));
        assertEquals(63, count(near, STONE));
        assertTrue(marks.contains(near), "su marca, en el mismo momento: el mundo puede guardarse antes de la vuelta siguiente");
        assertEquals(new Result(127, Why.OK), take(STONE, Integer.MAX_VALUE, near, far), "lo que hay entre los dos");
        assertEquals(192, has(STONE));
        assertEquals(List.of(64, 64, 64), java.util.Arrays.stream(mine).filter(s -> s != null).map(ItemStack::getAmount).toList());
        assertEquals(3, count(near, DIRT));
        assertEquals(new Result(0, Why.GONE), take(STONE, 1, near, far));
        assertEquals(new Result(0, Why.GONE), take(STONE, 1));
    }

    @Test void whatDoesNotFitStaysInItsChest() {
        for (int i = 0; i < 36; i++) mine[i] = of(DIRT, 64);
        mine[5] = of(STONE, 60);
        mine[9] = null;
        box(near, of(STONE, 64), of(STONE, 64));
        assertEquals(new Result(68, Why.OK), take(STONE, Integer.MAX_VALUE, near));
        assertEquals(60, count(near, STONE));
        assertEquals(new Result(0, Why.FULL), take(STONE, 1, near));
        assertEquals(60, count(near, STONE));
    }

    @Test void whatDoesNotStackGoesOneByOne() {
        STACKS.max = k -> k.equals("IRON_SWORD") ? 1 : 64;
        try {
            box(near, of(IRON_SWORD, 1), of(IRON_SWORD, 1), of(IRON_SWORD, 1));
            assertEquals(new Result(2, Why.OK), take(IRON_SWORD, 2, near));
            assertEquals(List.of(1, 1), java.util.Arrays.stream(mine).filter(s -> s != null).map(ItemStack::getAmount).toList());
        } finally {
            STACKS.max = k -> 64;
        }
    }

    /** Otro se llevó una parte entre dibujarlo y el clic: sale lo que queda, nunca de más. */
    @Test void twoAtOnceTakeNoMoreThanThereWas() {
        box(near, of(STONE, 50));
        ItemStack[] theirs = new ItemStack[36];
        Player other = player("Otro", theirs);
        assertEquals(40, withdraw.take(other, indexer, List.of(near), of(STONE, 1), 40).moved());
        assertEquals(new Result(10, Why.OK), take(STONE, 64, near));
        assertEquals(new Result(0, Why.GONE), take(STONE, 64, near));
    }

    /** Se comprueba con quien pide, aunque el indexador sea suyo; las dos mitades. */
    @Test void notFromAChestTheyCouldNotBreak() {
        box(near, of(STONE, 5));
        box(far, of(STONE, 7));
        closed.add(near);
        assertEquals(new Result(0, Why.NO_PERMISSION), take(STONE, 64, near));
        assertEquals(new Result(7, Why.OK), take(STONE, 64, near, far), "los demás siguen dando");
        BlockPos left = at(1, -1, 0);
        BlockPos right = at(2, -1, 0);
        pairs.put(left, List.of(left, right));
        pairs.put(right, List.of(left, right));
        box(left, of(DIRT, 5));
        box(right);
        closed.add(right);
        assertEquals(new Result(0, Why.NO_PERMISSION), take(DIRT, 64, left));
        assertEquals(5, count(left, DIRT));
    }

    @Test void notFromOneThatIsNoLongerJoined() {
        box(far, of(STONE, 5));
        grid.deactivate(grid.at(at(2, 0, 0)));
        assertEquals(new Result(0, Why.CUT), take(STONE, 64, far));
        Device r = put(RECEIVER, at(2, 0, 0));
        Device s = put(SENDER, at(10, 0, -8));
        put(PIPE, at(11, 0, -8));
        BlockPos linked = at(11, 1, -8);
        box(linked, of(STONE, 5), of(DIRT, 5));
        Links.toggle(s, r.id);
        grid.refresh(s);
        assertEquals(1, take(STONE, 1, linked).moved());
        Filter.mark(s, 0, of(DIRT, 1), ITEMS, STACKS);
        assertEquals(new Result(0, Why.CUT), take(STONE, 1, linked), "el enlace ya no deja pasar piedra");
        assertEquals(1, take(DIRT, 1, linked).moved());
    }

    @Test void oneThatIsStillBeingComparedWaits() {
        box(near, of(STONE, 5));
        found();
        chests.onUnload(near.chunk());
        assertEquals(new Result(0, Why.WAITING), take(STONE, 1, near));
    }

    @Test void whoTookSomethingIsSavedOnceASecondAfterTheChests() {
        box(near, of(STONE, 64));
        saves.second();
        for (int i = 0; i < 5; i++) take(STONE, 1, near);
        assertEquals(List.of(), saved);
        saves.second();
        assertEquals(List.of("cofres", "Sack"), saved);
        saves.second();
        assertEquals(2, saved.size());
        take(STONE, 1, near);
        when(player.isConnected()).thenReturn(false); // al salir ya lo guardó el servidor
        saves.second();
        assertEquals(List.of("cofres", "Sack", "cofres"), saved);
    }

    /** Quien está en la lista de una terminal saca solo si la lista lo deja, y con su nombre en la auditoría. */
    @Test void theListOfATerminalDecides() {
        com.sack.rpgroll.utilities.index.TerminalAccess access = new com.sack.rpgroll.utilities.index.TerminalAccess((p, d) -> false, (p, at) -> !closed.contains(at), index);
        Withdraw by = new Withdraw(nets, chests, access, STACKS, STACKS::kind, audit, saves);
        com.sack.rpgroll.utilities.device.Device terminal = put(TERMINAL, at(1, 0, -1));
        java.util.UUID me = java.util.UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(me);
        when(player.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        com.sack.rpgroll.utilities.device.Device d = piece(near, STONE, 10);
        closed.add(near);
        assertEquals(new Result(0, Why.NO_PERMISSION), by.take(player, terminal, List.of(near), of(STONE, 1), 5));
        com.sack.rpgroll.utilities.index.TerminalAccess.set(terminal, me, java.util.EnumSet.allOf(com.sack.rpgroll.utilities.index.TerminalAccess.Right.class));
        assertEquals(new Result(5, Why.OK), by.take(player, terminal, List.of(near), of(STONE, 1), 5));
        verify(audit).record("Sack", "indexer.take", near.toString(), "5 STONE");
        com.sack.rpgroll.utilities.index.TerminalAccess.set(terminal, me, java.util.EnumSet.of(com.sack.rpgroll.utilities.index.TerminalAccess.Right.SEE));
        assertEquals(new Result(0, Why.NO_PERMISSION), by.take(player, terminal, List.of(near), of(STONE, 1), 5));
        assertEquals(5, d.bins.amount(0));
    }

    @Test void eachOneIsNotedDown() {
        box(near, of(STONE, 5));
        box(far, of(STONE, 7));
        take(STONE, 10, near, far);
        verify(audit).record("Sack", "indexer.take", near.toString(), "5 STONE");
        verify(audit).record("Sack", "indexer.take", far.toString(), "5 STONE");
        take(DIRT, 1, near);
        verifyNoMoreInteractions(audit);
        verify(player, never()).saveData();
    }

    /** Fase 6A: lo que un cajón guarda, con el mismo permiso que abrirlo. */
    @Test void fromADrawer() {
        BlockPos p = at(1, 0, 1);
        com.sack.rpgroll.utilities.device.Device d = drawer(p, STONE, 500);
        nets.forget();
        assertEquals(new Result(100, Why.OK), take(STONE, 100, p));
        assertEquals(400, d.bins.amount(0));
        assertEquals(100, has(STONE));
        assertEquals(List.of(d), touched);
        closed.add(p);
        assertEquals(0, take(STONE, 100, p).moved());
        assertEquals(400, d.bins.amount(0));
    }
}
