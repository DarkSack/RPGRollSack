package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Lo que recuerda una terminal y los cálculos fuera del hilo principal. */
class AsksTest {
    private static final Way PLANKS = way("minecraft:planks", Way.Kind.CRAFT, "crafting_table", 0, "OAK_LOG", "OAK_PLANKS");
    private static final Way GEAR = way("gear", Way.Kind.TABLE, "station", 2, "IRON_INGOT", "gear");
    private static final Way DUST = way("crusher/dust", Way.Kind.MACHINE, "crusher", 0, "RAW_IRON", "dust");

    private final FakeStacks stacks = new FakeStacks();
    private final Map<String, String> data = new HashMap<>();
    private final Device terminal = mock(Device.class);
    private final Orders orders = mock(Orders.class);
    private final Session session = mock(Session.class);
    private final Player ana = mock(Player.class);
    private final Deque<Runnable> async = new ArrayDeque<>();
    private final Asks asks = new Asks(() -> new Ways(List.of(PLANKS, GEAR, DUST)), orders, stacks::kind, () -> new Asks.Limits(10_000, 2_000_000_000L), async::add, Runnable::run);

    private static Way way(String id, Way.Kind kind, String station, int tier, String from, String to) {
        return new Way(id, kind, station, tier, List.of(new Way.Need(List.of(from), 1)), Map.of(to, 1), kind == Way.Kind.CRAFT ? List.of(0, -1, -1, -1, -1, -1, -1, -1, -1) : List.of(), 0, 0, Set.of());
    }

    @BeforeEach void ready() {
        when(terminal.data(any())).thenAnswer(i -> data.get(i.<String>getArgument(0)));
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(1))).when(terminal).data(any(), any());
        when(ana.getUniqueId()).thenReturn(new UUID(0, 1));
        when(ana.hasPermission(any(String.class))).thenReturn(true);
        Stock stock = new Stock(stacks, stacks::kind, stacks::kind);
        stock.put(new BlockPos("w", 1, 1, 1), List.of(stacks.of("OAK_LOG", 10), stacks.of("IRON_INGOT", 2)), false);
        when(session.stock()).thenReturn(stock);
    }

    @Test void aTerminalRemembers() {
        assertTrue(Asks.prefer(terminal, "gear", "gear"));
        assertTrue(Asks.ban(terminal, "DIAMOND", true));
        assertEquals(Map.of("gear", "gear"), Asks.preferred(terminal));
        assertEquals(Set.of("DIAMOND"), Asks.banned(terminal));
        Asks.prefer(terminal, "gear", null);
        Asks.ban(terminal, "DIAMOND", false);
        assertNull(data.get("order_prefer"));
        assertNull(data.get("order_ban"));
        for (int i = 0; i < 64; i++) assertTrue(Asks.ban(terminal, "k" + i, true));
        assertFalse(Asks.ban(terminal, "otra", true));
        assertTrue(Asks.ban(terminal, "k3", true));
        Asks.forget(terminal);
        assertEquals(Set.of(), Asks.banned(terminal));
        data.put("order_ban", "{roto");
        data.put("order_prefer", "[1]");
        assertEquals(Set.of(), Asks.banned(terminal));
        assertEquals(Map.of(), Asks.preferred(terminal));
    }

    @Test void whatTheNetworkCanDo() {
        assertEquals(Set.of("OAK_PLANKS"), asks.craftable(ana, terminal));
        when(orders.bestTable(terminal)).thenReturn(2);
        when(orders.stations(terminal)).thenReturn(Set.of("crusher"));
        assertEquals(Set.of("OAK_PLANKS", "gear", "dust"), asks.craftable(ana, terminal));
        when(ana.hasPermission(any(String.class))).thenReturn(false); // las nuestras se pueden prohibir; las del juego no llevan permiso nuestro
        assertTrue(asks.craftable(ana, terminal).contains("OAK_PLANKS"));
    }

    @Test void whatOthersClaimedIsNotThere() {
        when(orders.claimed(terminal)).thenReturn(Map.of("OAK_LOG", 4L, "IRON_INGOT", 2L, "DIRT", 9L));
        assertEquals(Map.of("OAK_LOG", 6L), asks.stock(terminal, session));
    }

    /** Pedir otro cálculo tira el anterior, y cada persona lleva el suyo. */
    @Test void onlyTheLastOneAnswers() {
        Player leo = mock(Player.class);
        when(leo.getUniqueId()).thenReturn(new UUID(0, 2));
        List<String> got = new ArrayList<>();
        asks.plan(ana, terminal, session, "OAK_PLANKS", 3, (p, had) -> got.add("ana 3"));
        asks.plan(ana, terminal, session, "OAK_PLANKS", 4, (p, had) -> got.add("ana " + p.amount() + " " + p.verdict() + " " + had.get("OAK_LOG")));
        asks.plan(leo, terminal, session, "OAK_PLANKS", 11, (p, had) -> got.add("leo " + p.verdict()));
        assertEquals(List.of(), got, "se calcula fuera del hilo principal");
        async.forEach(Runnable::run);
        assertEquals(List.of("ana 4 OK 10", "leo MISSING"), got);
        async.clear();
        asks.most(ana, terminal, session, "OAK_PLANKS", 50, (n, had) -> got.add("llega a " + n));
        async.forEach(Runnable::run);
        assertEquals("llega a 10", got.getLast());
    }
}
