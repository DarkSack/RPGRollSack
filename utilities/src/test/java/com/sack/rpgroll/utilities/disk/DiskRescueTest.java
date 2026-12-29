package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Entry;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** /rpgu admin disk contra una base de verdad. */
class DiskRescueTest {
    private static final long DAY = 86_400_000L;
    @TempDir Path dir;
    private final FakeStacks stacks = new FakeStacks();
    private final LinkedBlockingQueue<Runnable> main = new LinkedBlockingQueue<>();
    private final List<String> said = new ArrayList<>();
    private final LangManager lang = mock(LangManager.class, i -> {
        String text = String.join(" ", java.util.Arrays.stream(i.getArguments()).filter(a -> !(a instanceof CommandSender))
                .map(a -> a instanceof Component c ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c) : String.valueOf(a)).toList());
        if (i.getMethod().getName().equals("send")) said.add(text);
        return i.getMethod().getReturnType() == Component.class ? Component.text(text) : null;
    });
    private final UUID ana = UUID.randomUUID();
    private final UUID drive = UUID.randomUUID();
    private final Map<UUID, Player> online = new HashMap<>();
    private final ItemStack[] slots = new ItemStack[36];
    private final AuditLog audit = mock(AuditLog.class);
    private final PlayerSaves saves = mock(PlayerSaves.class);
    private final DiskItems items = mock(DiskItems.class);
    private long clock = 100 * DAY;
    private Database db;
    private DiskStore store;
    private DiskRescue rescue;

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        store = new DiskStore(new DiskRepository(db), stacks, stacks::kind, t -> 1_024, main::add, () -> clock);
        when(items.with(any(), any(), any())).thenAnswer(i -> stacks.of("PAPER#" + i.<Ticket>getArgument(1).key(), 1));
        when(items.lore(any())).thenReturn(List.of(Component.text("lo de dentro")));
        OfflinePlayer who = mock(OfflinePlayer.class);
        when(who.getUniqueId()).thenReturn(ana);
        rescue = new DiskRescue(lang, store, items, stacks, saves, audit, n -> n.equals("Ana") ? who : null, online::get, () -> 30, () -> clock);
        store.load(drive);
        turn();
    }

    @AfterEach void close() { db.close(); }

    /** Lo que se guarda y lo que vuelve de la base. */
    private void turn() {
        try {
            for (int i = 0; i < 3; i++) {
                if (store.pending()) {
                    db.transaction(store.take()).join();
                    store.done(null);
                }
                db.submit(c -> null).join();
                for (Runnable r = main.poll(20, TimeUnit.MILLISECONDS); r != null; r = main.poll(5, TimeUnit.MILLISECONDS)) r.run();
            }
        } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }

    private Player player(String name, UUID id) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(id);
        when(p.isConnected()).thenReturn(true);
        online.put(id, p);
        return p;
    }

    private CommandSender console() {
        CommandSender s = mock(CommandSender.class);
        when(s.getName()).thenReturn("CONSOLE");
        doAnswer(i -> said.add(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(i.getArgument(0)))).when(s).sendMessage(any(Component.class));
        return s;
    }

    private Disk inside() {
        Disk d = store.create("disk_1k", drive, ana);
        d.add(stacks.of("STONE", 1), 10, false);
        return d;
    }

    private Ticket lost() {
        Ticket t = store.leave(inside().id(), ana).orElseThrow();
        turn();
        store.lost(t);
        turn();
        return t;
    }

    private void run(CommandSender s, String... a) {
        said.clear();
        rescue.handle(s, a);
        turn();
    }

    @Test void theListSaysWhereEachOneIs() {
        inside();
        store.leave(inside().id(), ana);
        lost();
        clock += 3 * DAY;
        run(console(), "list", "Ana");
        assertEquals("rpgu.disk.head player Ana count 3", said.getFirst());
        List<String> lines = said.stream().filter(x -> x.startsWith("rpgu.disk.line")).toList();
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).contains("rpgu.disk.lost days 27"), "los perdidos antes: " + lines);
        assertTrue(lines.get(1).contains("rpgu.disk.outside"));
        assertTrue(lines.get(2).contains("rpgu.disk.inside"));
        assertEquals(3, said.stream().filter("lo de dentro"::equals).count());
        run(console(), "list", "Nadie");
        assertEquals(List.of("rpgu.player_unknown player Nadie"), said);
        run(console(), "list");
        assertEquals(List.of("rpgu.disk.usage"), said);
    }

    @Test void restoringMakesTheOldOneWorthless() {
        Ticket old = lost();
        Player admin = player("Sack", UUID.randomUUID());
        run(admin, "restore", old.id().toString());
        assertEquals(List.of("rpgu.disk.confirm id " + old.id()), said);
        assertNull(slots[0]);
        run(admin, "restore", old.id().toString(), "confirm");
        assertEquals(List.of("rpgu.disk.restored player Sack"), said);
        Ticket now = new Ticket(old.id(), stacks.kind(slots[0]).substring(6));
        assertNotEquals(old, now);
        assertEquals(Entry.COPY, check(old));
        assertEquals(Entry.OK, check(now));
        assertNull(new DiskRepository(db).byId(old.id()).join().orElseThrow().lostAt());
        verify(saves).touch(admin);
        verify(audit).record(eq("Sack"), eq("disk.admin.restore"), eq(old.id().toString()), anyString());
    }

    private Entry check(Ticket t) {
        var f = store.check(t);
        turn();
        return f.join();
    }

    @Test void whenItIsRefusedNothingChanges() {
        Player admin = player("Sack", UUID.randomUUID());
        Disk in = inside();
        run(admin, "restore", in.id().toString(), "confirm");
        assertEquals(List.of("rpgu.disk.is_inside"), said);
        Ticket t = lost();
        java.util.Arrays.fill(slots, stacks.of("DIRT", 1));
        run(admin, "restore", t.id().toString(), "confirm");
        assertEquals(List.of("rpgu.disk.full player Sack"), said);
        assertEquals(Entry.OK, check(t));
        run(admin, "restore", UUID.randomUUID().toString(), "confirm");
        assertTrue(said.getFirst().startsWith("rpgu.disk.unknown"));
        run(admin, "restore", "abc", "confirm");
        assertEquals(List.of("rpgu.disk.usage"), said);
        verifyNoInteractions(audit);
    }

    /** Desde la consola se le da a quien lo tuvo, si está. */
    @Test void fromTheConsoleItGoesToWhoHadIt() {
        Ticket t = lost();
        run(console(), "restore", t.id().toString(), "confirm");
        assertEquals(List.of("rpgu.disk.nobody"), said);
        player("Ana", ana);
        run(console(), "restore", t.id().toString(), "confirm");
        assertEquals(List.of("rpgu.disk.restored player Ana"), said);
        assertNotNull(slots[0]);
    }

    /** La limpieza puede borrarlo justo cuando se está usando: lo de dentro no se pierde. */
    @Test void theCleaningNeverEmptiesOneInUse() {
        Ticket t = lost();
        var f = store.check(t);                                    // leído de la base, aún sin contestar
        db.submit(c -> null).join();
        store.forgetLost(clock + 1).join();
        turnMainOnly();
        assertEquals(Entry.OK, f.join());
        store.enter(t, drive, ana);
        turn();
        assertEquals(1, new DiskRepository(db).byId(t.id()).join().orElseThrow().lines().size());
        clock += 40 * DAY;
        assertEquals(0, store.forgetLost(clock).join(), "ya no está perdido");
    }

    private void turnMainOnly() {
        try {
            for (Runnable r = main.poll(20, TimeUnit.MILLISECONDS); r != null; r = main.poll(5, TimeUnit.MILLISECONDS)) r.run();
        } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }

    @Test void everyLineHasItsText() {
        for (String l : List.of("es", "en", "pt_BR")) {
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/lang/" + l + ".yml"));
            for (String k : List.of("usage", "head", "line", "inside", "outside", "lost", "more", "confirm", "unknown", "is_inside", "nobody", "full", "restored")) {
                assertTrue(y.isString("rpgu.disk." + k), l + " " + k);
            }
        }
    }
}
