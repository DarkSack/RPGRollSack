package com.sack.rpgroll.utilities.order;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.google.gson.Gson;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** /rpgu admin orders contra una base de verdad. */
class OrderAdminTest {
    private static final Plan PLAN = new Plan("CHEST", 12, Plan.Verdict.OK, List.of(new Plan.Step("chest", 12, List.of("PLANKS"))), Map.of("PLANKS", 96L), Map.of(), Map.of(), 0);
    @TempDir Path dir;
    private final List<String> said = new ArrayList<>();
    private final LangManager lang = mock(LangManager.class, i -> {
        String text = String.join(" ", java.util.Arrays.stream(i.getArguments()).filter(a -> !(a instanceof CommandSender))
                .flatMap(a -> a instanceof Object[] all ? java.util.Arrays.stream(all) : java.util.stream.Stream.of(a))
                .map(a -> a instanceof Component c ? PlainTextComponentSerializer.plainText().serialize(c) : String.valueOf(a)).toList());
        if (i.getMethod().getName().equals("send")) said.add(text);
        return i.getMethod().getReturnType() == Component.class ? Component.text(text) : i.getMethod().getReturnType() == String.class ? text : null;
    });
    private final CommandSender admin = mock(CommandSender.class);
    private final Orders orders = mock(Orders.class);
    private final Map<UUID, Device> loaded = new HashMap<>();
    private final UUID ana = UUID.randomUUID();
    private Database db;
    private DeviceRepository repo;
    private OrderAdmin command;

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        repo = new DeviceRepository(db);
        doAnswer(i -> said.add(PlainTextComponentSerializer.plainText().serialize(i.<Component>getArgument(0)))).when(admin).sendMessage(any(Component.class));
        when(admin.getName()).thenReturn("Sack");
        command = new OrderAdmin(lang, repo, orders, () -> Set.of("crafting_processor"), id -> Optional.ofNullable(loaded.get(id)), id -> id.equals(ana) ? "Ana" : "?", Component::text, Runnable::run);
    }

    @AfterEach void close() { db.close(); }

    private Order put(int x, long at, String type, boolean carried) {
        Order o = Order.of(ana, PLAN, false, at);
        repo.insert(new DeviceRow(UUID.randomUUID(), type, carried ? null : new BlockPos("w", x, 64, 0), ana, "PRIVATE", DeviceState.OFF,
                new Gson().toJson(Map.of("order", o.write())), false, Map.of())).join();
        return o;
    }

    private static String number(Order o) { return o.id().toString().substring(0, 8); }

    private List<String> say(String... a) {
        said.clear();
        command.handle(admin, a);
        db.submit(c -> null).join(); // la respuesta sale al acabar la consulta de antes
        for (int i = 0; i < 200 && said.isEmpty(); i++) {
            try { Thread.sleep(5); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
        return List.copyOf(said);
    }

    @Test void allOfThemLoadedOrNotOldestFirst() {
        Order late = put(5, 200, "crafting_processor", false);
        Order early = put(9, 100, "crafting_processor", false);
        put(1, 50, "crafting_processor", true);
        put(2, 60, "chest", false);
        UUID id = repo.placed(Set.of("crafting_processor")).join().stream().filter(r -> r.pos().x() == 5).findFirst().orElseThrow().id();
        Device d = mock(Device.class);
        loaded.put(id, d);
        late.why = Order.Why.LOST;
        when(orders.of(d)).thenReturn(Optional.of(late));
        List<String> out = say();
        assertEquals(3, out.size(), out.toString());
        assertEquals("rpgu.orders.head count 2", out.get(0));
        assertEquals("rpgu.orders.line number " + number(early) + " name Ana count 12 item CHEST state rpgu.orders.away x 9 y 64 z 0 world w", out.get(1));
        assertTrue(out.get(2).contains(number(late)) && out.get(2).contains("rpgu.orders.stopped"), out.get(2));
    }

    @Test void aLoadedOneThatIsFreeIsNotListed() {
        put(5, 200, "crafting_processor", false);
        Device d = mock(Device.class);
        loaded.put(repo.placed(Set.of("crafting_processor")).join().getFirst().id(), d);
        when(orders.of(d)).thenReturn(Optional.empty());
        assertEquals(List.of("rpgu.orders.head count 0"), say());
    }

    @Test void onlySomeWhenThereAreMany() {
        for (int i = 0; i < OrderAdmin.SHOWN + 3; i++) put(i, i, "crafting_processor", false);
        List<String> out = say();
        assertEquals(OrderAdmin.SHOWN + 2, out.size());
        assertEquals("rpgu.orders.more count 3", out.getLast());
    }

    @Test void cancellingAsksFirst() {
        Order o = put(5, 200, "crafting_processor", false);
        Device d = mock(Device.class);
        loaded.put(repo.placed(Set.of("crafting_processor")).join().getFirst().id(), d);
        when(orders.of(d)).thenReturn(Optional.of(o));
        assertEquals(List.of("rpgu.orders.confirm number " + number(o)), say("cancel", number(o)));
        verify(orders, never()).cancel(any(), any());
        assertEquals(List.of("rpgu.orders.cancelled number " + number(o)), say("cancel", number(o), "confirm"));
        verify(orders).cancel(d, "Sack");
        o.cancel();
        assertEquals(List.of("rpgu.orders.already number " + number(o)), say("cancel", number(o), "confirm"));
        assertEquals(List.of("rpgu.orders.unknown number nada"), say("cancel", "nada", "confirm"));
        assertEquals(List.of("rpgu.orders.usage"), say("cancel"));
        assertEquals(List.of("rpgu.orders.usage"), say("borra", number(o)));
    }

    @Test void oneNotLoadedWaits() {
        Order o = put(5, 200, "crafting_processor", false);
        assertEquals(List.of("rpgu.orders.later number " + number(o)), say("cancel", number(o), "confirm"));
        verify(orders).drop(o.id(), "Sack");
        verify(orders, never()).cancel(any(), any());
    }
}
