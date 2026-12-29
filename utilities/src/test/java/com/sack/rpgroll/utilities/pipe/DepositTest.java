package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Deposit;
import com.sack.rpgroll.utilities.index.Deposit.Why;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.StorePriority;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Guardar por una terminal lo que lleva quien la usa. */
class DepositTest extends IndexerFixture {
    final Set<BlockPos> closed = new HashSet<>();
    final AuditLog audit = mock(AuditLog.class);
    final PlayerSaves saves = new PlayerSaves(() -> { }, audit, STACKS::kind);
    boolean allowed = true;
    final TerminalAccess access = new TerminalAccess((p, d) -> allowed, (p, at) -> !closed.contains(at), index);
    final Deposit deposit = new Deposit(nets, chests, access, STACKS, saves);
    final Device terminal = put(TERMINAL, at(1, 0, -1));
    final ItemStack[] mine = new ItemStack[41];
    final UUID me = UUID.randomUUID();
    final Player player = mock(Player.class);

    @BeforeEach void ready() {
        for (int x = 1; x <= 8; x++) put(PIPE, at(x, 0, 0));
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getItem(anyInt())).thenAnswer(i -> mine[i.<Integer>getArgument(0)]);
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(player.getInventory()).thenReturn(inv);
        when(player.getName()).thenReturn("Ana");
        when(player.getUniqueId()).thenReturn(me);
        when(player.hasPermission("rpgutilities.machine.use")).thenReturn(true);
    }

    /** Dónde se ve ya algo así. */
    private List<BlockPos> holding(ItemStack s) {
        return new ArrayList<>(boxes.keySet()).stream().filter(p -> chests.count(p, x -> STACKS.similar(x, s)) > 0).toList();
    }

    private Deposit.Result put(int slot, int amount) {
        nets.forget();
        return deposit.put(player, terminal, slot, amount, this::holding);
    }

    private Deposit.Result put(Material m, int n) {
        mine[9] = of(m, n);
        return put(9, Integer.MAX_VALUE);
    }

    private List<BlockPos> to(Material m) {
        Deposit.Result r = put(m, 1);
        assertEquals(1, r.moved());
        return r.touched();
    }

    private void remove(BlockPos p) {
        Device d = stores.remove(p);
        if (d != null) {
            grid.deactivate(d);
            index.remove(d.id);
        }
        boxes.remove(p);
    }

    @Test void theOrderWithinTheSamePriority() {
        BlockPos has = at(1, 1, 0), diskHas = at(2, 1, 0), disk = at(3, 1, 0), chestHas = at(4, 1, 0), chest = at(5, 1, 0), empty = at(6, 1, 0), bin = at(7, 1, 0);
        drawer(empty, STONE, 1).bins.remove(0, 1, false);
        drawer(bin, DIRT, 1);
        chest(chest);
        chest(chestHas, of(STONE, 1));
        drive(disk, "disk_1k");
        disks.type.insert(drive(diskHas, "disk_1k"), of(STONE, 1), false);
        drawer(has, STONE, 1);
        Device machine = put(new Box(9), at(8, 1, 0));
        for (BlockPos next : List.of(has, diskHas, disk, chestHas, chest)) {
            assertEquals(List.of(next), to(STONE));
            remove(next);
        }
        Deposit.Result none = put(STONE, 5);
        assertEquals(new Deposit.Result(0, 5, Why.FULL, List.of()), none, "ni el cajón vacío, ni el de otra cosa, ni la máquina");
        assertEquals(5, mine[9].getAmount());
        assertTrue(STACKS.empty(machine.inventory.get(0)));
    }

    @Test void aHigherPriorityGoesFirst() {
        drawer(at(1, 1, 0), STONE, 1);
        chest(at(2, 1, 0), of(STONE, 1));
        Device d = drive(at(3, 1, 0), "disk_1k");
        StorePriority.cycle(d);
        assertEquals(List.of(d.pos), to(STONE));
    }

    @Test void whatDoesNotFitStaysWhereItWas() {
        chest(at(1, 1, 0));
        ItemStack[] full = boxes.get(at(1, 1, 0));
        java.util.Arrays.fill(full, of(DIRT, 64));
        full[3] = of(STONE, 60);
        assertEquals(new Deposit.Result(4, 60, Why.FULL, List.of(at(1, 1, 0))), put(STONE, 64));
        assertEquals(60, mine[9].getAmount());
        mine[10] = of(DIRT, 5);
        assertEquals(new Deposit.Result(0, 1, Why.FULL, List.of()), put(10, 1), "con el derecho, uno");
        assertEquals(5, mine[10].getAmount());
        assertEquals(new Deposit.Result(0, 0, Why.NOTHING, List.of()), put(11, 64));
    }

    @Test void allButTheBarTheArmorAndTheOtherHand() {
        for (int i = 0; i < 41; i++) mine[i] = of(STONE, 2);
        chest(at(1, 1, 0));
        nets.forget();
        assertEquals(new Deposit.Result(54, 0, Why.OK, List.of(at(1, 1, 0))), deposit.all(player, terminal, this::holding));
        for (int i = 0; i < 41; i++) assertEquals(i >= 9 && i < 36, STACKS.empty(mine[i]), "casilla " + i);
        saves.record();
        verify(audit).record("Ana", "store.put", terminal.id.toString(), "54 STONE");
    }

    @Test void onlyWhereItCouldArrive() {
        put(BRIDGE, at(9, 0, 0), WEST);
        put(PIPE, at(10, 0, 0));
        chest(at(10, 1, 0), of(STONE, 1));
        nets.forget();
        assertTrue(nets.of(terminal).stream().anyMatch(f -> f.chest().equals(at(10, 1, 0))), "se ve y se saca");
        assertEquals(0, put(STONE, 1).moved(), "el puente solo deja venir");
    }

    /** Un enlace de ida, con una marca, y otro de vuelta: solo se guarda lo marcado. */
    @Test void aMarkOnTheWayCounts() {
        Device here = put(SENDER, at(9, 0, 0));
        Device there = put(RECEIVER, at(9, 0, -9));
        put(PIPE, at(10, 0, -9));
        Device back = put(SENDER, at(11, 0, -9));
        Device home = put(RECEIVER, at(8, 0, 1));
        chest(at(10, 1, -9));
        Links.toggle(here, there.id);
        Links.toggle(back, home.id);
        grid.refresh(here);
        grid.refresh(back);
        assertEquals(1, put(STONE, 1).moved());
        Filter.mark(here, 0, of(DIRT, 1), ITEMS, STACKS);
        assertEquals(0, put(STONE, 1).moved());
        assertEquals(1, put(DIRT, 1).moved());
    }

    @Test void notInAChestTheyCouldNotTouch() {
        chest(at(1, 1, 0));
        closed.add(at(1, 1, 0));
        assertEquals(new Deposit.Result(0, 3, Why.NO_PERMISSION, List.of()), put(STONE, 3));
        chest(at(2, 1, 0));
        assertEquals(List.of(at(2, 1, 0)), put(STONE, 3).touched());
    }

    /** Una pieza del dueño de la terminal obedece a la lista; lo demás, a su protección. */
    @Test void theListDecidesOnTheOwnersPieces() {
        Device d = piece(at(1, 1, 0), STONE, 1);
        closed.add(d.pos);
        chest(at(2, 1, 0));
        closed.add(at(2, 1, 0));
        assertEquals(Why.NO_PERMISSION, put(STONE, 3).why());
        allowed = false;
        TerminalAccess.set(terminal, me, EnumSet.of(Right.SEE, Right.PUT));
        assertEquals(new Deposit.Result(3, 0, Why.OK, List.of(d.pos)), put(STONE, 3));
        assertEquals(Why.NO_PERMISSION, put(DIRT, 3).why(), "el cofre del juego sigue protegido");
        TerminalAccess.set(terminal, me, EnumSet.of(Right.SEE, Right.TAKE));
        assertEquals(new Deposit.Result(0, 0, Why.NO_PERMISSION, List.of()), put(STONE, 3));
        TerminalAccess.set(terminal, me, EnumSet.of(Right.PUT));
        assertEquals(0, put(STONE, 3).moved(), "sin mirar no sirve guardar");
    }

    /** El clic llega fuera de la vuelta de las tuberías: sin su marca, un cofre guardado en mal momento duplicaría. */
    @Test void theChestIsMarkedInTheSameClick() {
        chest(at(1, 1, 0));
        put(STONE, 3);
        assertEquals(Set.of(at(1, 1, 0)), marks);
    }

    @Test void anIndexerDoesNotStore() {
        chest(at(1, 1, 0));
        mine[9] = of(STONE, 1);
        nets.forget();
        assertEquals(0, deposit.put(player, indexer, 9, 1, this::holding).moved());
    }

    @Test void aDriveWithoutEnergyGetsNothing() {
        Device d = drive(at(1, 1, 0), "disk_1k");
        com.sack.rpgroll.utilities.api.EnergySpec.setStored(d, 0);
        disks.type.tick(d, 20);
        assertEquals(Why.FULL, put(STONE, 3).why());
        assertEquals(3, mine[9].getAmount());
    }
}
