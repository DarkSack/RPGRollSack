package com.sack.rpgroll.cooking.contest;

import com.sack.rpgroll.common.storage.Database;
import com.sack.rpgroll.cooking.CookingSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlContestStoreTest {

    @TempDir Path dir;

    @Test
    void keepsTheRankingAndThePrizes() throws Exception {
        UUID ana = new UUID(0, 1);
        UUID leo = new UUID(0, 2);
        Contest contest = new Contest(new UUID(3, 3), "loaf", 1000, 2000, false, List.of());
        try (Database db = Database.open("Prueba", dir, null, getClass().getClassLoader(), CookingSchema.STEPS, Logger.getAnonymousLogger())) {
            SqlContestStore store = new SqlContestStore(db);
            assertNull(store.load().join().last());
            store.start(contest).join();
            for (Contest.Entry e : List.of(new Contest.Entry(ana, "Ana", 1, 1100), new Contest.Entry(leo, "Leo", 2, 1200), new Contest.Entry(ana, "Ana", 3, 1300))) {
                contest.enter(e);
                store.enter(contest.id(), e).join();
            }
            Contest back = store.load().join().last();
            assertEquals(contest.ranking(), back.ranking());
            assertEquals(2000, back.ends());
            assertFalse(back.closed());
            assertTrue(store.finish(contest).join());
            assertFalse(store.finish(contest).join());
            assertTrue(store.load().join().last().closed());
            assertEquals(List.of(new ContestStore.Prize(contest.id(), ana, "loaf", 3, 1), new ContestStore.Prize(contest.id(), leo, "loaf", 2, 2)),
                    store.load().join().prizes().stream().sorted(java.util.Comparator.comparingInt(ContestStore.Prize::place)).toList());
            assertTrue(store.rewarded(contest.id(), ana).join());
            assertFalse(store.rewarded(contest.id(), ana).join());
            assertEquals(1, store.load().join().prizes().size());
        }
    }
}
