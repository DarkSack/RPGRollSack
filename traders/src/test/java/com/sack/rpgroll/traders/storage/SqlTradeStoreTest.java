package com.sack.rpgroll.traders.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.stall.Stall;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

class SqlTradeStoreTest {

    static final Logger LOG = Logger.getLogger("test");

    @TempDir Path dir;
    Database db;
    SqlTradeStore store;
    final UUID player = UUID.randomUUID();

    Database open() throws Exception {
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", LOG);
    }

    @BeforeEach
    void setUp() throws Exception {
        db = open();
        store = new SqlTradeStore(db, LOG);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    JournalRow row(UUID tx, JournalState state, long at) {
        return new JournalRow(tx, player, "cave_goblin", "cave_goblin_iron", state, new byte[]{1, 2}, new byte[]{3},
                null, 0, 1000, at);
    }

    @Test
    void journalUpsertKeepsLastState() {
        UUID tx = UUID.randomUUID();
        store.saveJournal(row(tx, JournalState.PENDING, 1000));
        store.saveJournal(row(tx, JournalState.TAKEN, 1001));
        store.saveJournal(row(tx, JournalState.COMMITTED, 1002));
        store.flush();
        JournalRow r = store.journal(tx).join().orElseThrow();
        assertEquals(JournalState.COMMITTED, r.state());
        assertEquals(1002, r.updatedAt());
        assertArrayEquals(new byte[]{1, 2}, r.taken());
        assertEquals(1, store.history(player, 10).join().size());
        assertEquals(1, r.times());
    }

    @Test
    void theJournalKeepsHowManyTimes() {
        JournalRow r = new JournalRow(UUID.randomUUID(), player, "farmer", "bread", JournalState.PENDING, new byte[0],
                new byte[0], null, 160, 64, 1, 1);
        store.saveJournal(r);
        store.saveJournal(r.withTaken(new byte[]{1}, 2).withState(JournalState.COMMITTED, 3));
        store.flush();
        assertEquals(64, store.journal(r.tx()).join().orElseThrow().times());
    }

    @Test
    void openJournalListsOnlyPendingAndTaken() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        store.saveJournal(row(a, JournalState.PENDING, 1));
        store.saveJournal(row(b, JournalState.TAKEN, 1));
        store.saveJournal(row(UUID.randomUUID(), JournalState.COMMITTED, 1));
        store.saveJournal(row(UUID.randomUUID(), JournalState.ROLLED_BACK, 1));
        store.flush();
        assertEquals(java.util.Set.of(a, b),
                store.openJournal().stream().map(JournalRow::tx).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void totalsAddUpWhatWasDone() {
        Object[][] rows = {
                {"farmer", "wheat", JournalState.COMMITTED, "oro", -3.0, 2000L},
                {"farmer", "wheat", JournalState.MAILED, "oro", -4.5, 2001L},
                {"farmer", "wheat", JournalState.COMMITTED, "gemas", -1.0, 2000L},
                {"blacksmith", "wheat", JournalState.COMMITTED, "oro", 10.0, 2000L},
                {"farmer", "swap", JournalState.COMMITTED, null, 0.0, 2000L},
                {"farmer", "wheat", JournalState.COMMITTED, "oro", -100.0, 1999L},
                {"farmer", "wheat", JournalState.ROLLED_BACK, "oro", -100.0, 2000L},
                {"farmer", "wheat", JournalState.ABANDONED, "oro", -100.0, 2000L},
                {"farmer", "wheat", JournalState.TAKEN, "oro", -100.0, 2000L}};
        for (Object[] r : rows) {
            store.saveJournal(new JournalRow(UUID.randomUUID(), player, (String) r[0], (String) r[1], (JournalState) r[2],
                    new byte[0], new byte[0], (String) r[3], (double) r[4], (long) r[5], (long) r[5]));
        }
        store.saveJournal(new JournalRow(UUID.randomUUID(), player, "farmer", "bread", JournalState.COMMITTED, new byte[0],
                new byte[0], "oro", 160, 64, 2000, 2000));
        store.flush();
        assertEquals(Set.of(new TradeTotal("farmer", "wheat", "oro", 2, 0, 7.5),
                new TradeTotal("farmer", "bread", "oro", 64, 160, 0),
                new TradeTotal("farmer", "wheat", "gemas", 1, 0, 1),
                new TradeTotal("blacksmith", "wheat", "oro", 1, 10, 0),
                new TradeTotal("farmer", "swap", null, 1, 0, 0)), Set.copyOf(store.totals(2000).join()));
    }

    @Test
    void mailRoundTrip() {
        store.addMail(new MailRow(0, player, new byte[]{9, 8, 7}, "gold", 24.5, "entrega fallida", 5));
        store.flush();
        List<MailRow> mail = store.mail(player).join();
        assertEquals(1, mail.size());
        assertArrayEquals(new byte[]{9, 8, 7}, mail.get(0).items());
        assertEquals("gold", mail.get(0).currency());
        assertEquals(24.5, mail.get(0).money());
        store.deleteMail(mail.get(0).id());
        store.flush();
        assertTrue(store.mail(player).join().isEmpty());
    }

    @Test
    void usageSurvivesReopen() throws Exception {
        UsageRow u = new UsageRow("player:" + player + ":cave_goblin", "cave_goblin_iron", 3, 123456789L);
        store.saveUsage(u);
        store.saveUsage(new UsageRow(u.scopeKey(), u.tradeId(), 4, u.windowStart()));
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(List.of(new UsageRow(u.scopeKey(), u.tradeId(), 4, 123456789L)), store.allUsage());
        store.deleteUsage(u.scopeKey(), u.tradeId());
        store.flush();
        assertTrue(store.allUsage().isEmpty());
    }

    @Test
    void instancesSurviveReopen() throws Exception {
        TraderInstance kept = new TraderInstance(UUID.randomUUID(), "blacksmith", "world", 10.5, 64, -3.5, 90f, 5, 0);
        TraderInstance gone = new TraderInstance(UUID.randomUUID(), "farmer", "world", 0, 70, 0, 0f, 6, 0);
        store.saveInstance(kept);
        store.saveInstance(kept);
        store.saveInstance(gone);
        store.deleteInstance(gone.id());
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(List.of(kept), store.allInstances());
    }

    @Test
    void stallsSurviveReopen() throws Exception {
        UUID owner = UUID.randomUUID();
        Stall empty = new Stall(UUID.randomUUID(), owner, null, "world", 10, 64, -3, 180f);
        Stall gone = new Stall(UUID.randomUUID(), owner, null, "world", 0, 70, 0, 0f);
        Stall open = new Stall(empty.id(), owner, UUID.randomUUID(), "world", 10, 64, -3, 180f, BlockFace.UP);
        store.saveStall(empty);
        store.saveStall(gone);
        store.saveStall(open);
        store.deleteStall(gone.id());
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(List.of(open), store.allStalls());
        store.saveStall(empty);
        store.flush();
        assertEquals(List.of(empty), store.allStalls());
    }

    @Test
    void demandSurvivesReopen() throws Exception {
        store.saveDemand(new DemandRow("farmer", "farmer_wheat", 0.05, 1, 1, 0.05));
        DemandRow last = new DemandRow("farmer", "farmer_wheat", 0.06, 2, 1, 0.06);
        store.saveDemand(last);
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(List.of(last), store.allDemand());
    }

    @Test
    void reputationSurvivesReopenAndKeepsOneRowPerTarget() throws Exception {
        UUID ana = new UUID(0, 1);
        store.saveReputation(new ReputationRow(ana, "trader:farmer", 3, 1, 20_000, 3, 20_000));
        ReputationRow last = new ReputationRow(ana, "trader:farmer", -4.5, 2, 20_001, 1, Long.MIN_VALUE);
        ReputationRow other = new ReputationRow(ana, "faction:gremio", 1, 2, 20_001, 0, 0);
        store.saveReputation(last);
        store.saveReputation(other);
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(Set.of(last, other), Set.copyOf(store.allReputation()));
        assertEquals(2, store.allReputation().size());
    }

    @Test
    void contractsAndRerollsSurviveReopenAndKeepOneRowEach() throws Exception {
        UUID ana = new UUID(0, 1);
        UUID bob = new UUID(0, 2);
        store.saveContract(new ContractRow(ana, "saco_trigo_32", "campo", ContractState.ACTIVE, 1, 2, 0));
        ContractRow done = new ContractRow(ana, "saco_trigo_32", "campo", ContractState.DONE, 1, 2, 3);
        ContractRow other = new ContractRow(ana, "carga_pan_16", "mina", ContractState.ACTIVE, 1, 2, 0);
        ContractRow bobs = new ContractRow(bob, "saco_trigo_32", "campo", ContractState.FAILED, 1, 2, 3);
        store.saveContract(done);
        store.saveContract(other);
        store.saveContract(bobs);
        store.saveReroll(new RerollRow(ana, "campo", 20_000, 1));
        RerollRow second = new RerollRow(ana, "campo", 20_000, 2);
        store.saveReroll(second);
        store.flush();
        db.close();
        db = open();
        store = new SqlTradeStore(db, LOG);
        assertEquals(Set.of(done, other, bobs), Set.copyOf(store.allContracts()));
        assertEquals(3, store.allContracts().size());
        assertEquals(List.of(second), store.allRerolls());
    }
}
