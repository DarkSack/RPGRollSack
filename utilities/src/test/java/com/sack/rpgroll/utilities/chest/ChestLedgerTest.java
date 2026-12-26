package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.chest.ChestLedger.Row;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChestLedgerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final BlockPos AT = new BlockPos("w", 1, 64, -3);

    private static ChestMark mark(long base, Map<String, Integer> open) {
        return new ChestMark(ID, AT, base, open);
    }

    private static Row row(long seq, Map<String, Integer> net) {
        return new Row(ID, AT, seq, net);
    }

    private static final List<Row> TWO = List.of(row(1, Map.of("iron", -16)), row(2, Map.of("iron", -16)));

    @Test void theChestThatWentBackIsMissingWhatTheBaseHasAfterItsMark() {
        assertEquals(Map.of("iron", -32), ChestLedger.correction(mark(0, Map.of()), TWO));
        assertEquals(Map.of("iron", -16), ChestLedger.correction(mark(1, Map.of()), TWO));
    }

    @Test void whatTheChestAlreadyCarriesIsNotRepeated() {
        assertEquals(Map.of(), ChestLedger.correction(mark(1, Map.of("iron", -16)), TWO));
        assertEquals(Map.of(), ChestLedger.correction(mark(2, Map.of()), TWO));
        assertEquals(Map.of("iron", -11), ChestLedger.correction(mark(1, Map.of("iron", -5)), TWO));
    }

    @Test void theChestThatIsAheadGivesBackWhatTheBaseNeverSaved() {
        assertEquals(Map.of("iron", 16), ChestLedger.correction(mark(0, Map.of("iron", -16)), List.of()));
        assertEquals(Map.of("gold", -3, "iron", 16),
                ChestLedger.correction(mark(2, Map.of("iron", -16, "gold", 3)), TWO));
    }

    @Test void aBatchThatCancelsOutIsNotSent() {
        ChestLedger l = new ChestLedger(mark(0, Map.of()));
        l.moved("iron", 5);
        l.moved("iron", -5);
        assertEquals(Optional.empty(), l.take());
        assertEquals(mark(0, Map.of()), l.mark());
    }

    @Test void itemsDoNotMix() {
        ChestLedger l = new ChestLedger(mark(4, Map.of()));
        l.moved("iron", -5);
        l.moved("gold", 2);
        l.moved("iron", -1);
        assertEquals(row(5, Map.of("iron", -6, "gold", 2)), l.take().orElseThrow());
        assertEquals(Optional.empty(), l.take());
    }

    @Test void confirmingOneLeavesTheOthersOpen() {
        ChestLedger l = new ChestLedger(mark(0, Map.of()));
        l.moved("iron", -16);
        Row one = l.take().orElseThrow();
        l.moved("iron", -4);
        Row two = l.take().orElseThrow();
        l.moved("gold", 1);
        l.confirmed(one.seq());
        assertEquals(mark(1, Map.of("iron", -4, "gold", 1)), l.mark());
        assertEquals(List.of(two), l.unconfirmed());
        l.confirmed(two.seq());
        assertEquals(mark(2, Map.of("gold", 1)), l.mark());
        assertEquals(3, l.take().orElseThrow().seq());
    }

    @Test void aRetryIsTheSameBatchWithItsNumber() {
        ChestLedger l = new ChestLedger(mark(0, Map.of()));
        l.moved("iron", -16);
        Row one = l.take().orElseThrow();
        l.moved("iron", -1);
        assertEquals(List.of(one), l.unconfirmed());
        l.confirmed(1);
        l.confirmed(1); // la respuesta repetida no resta dos veces
        assertEquals(mark(1, Map.of("iron", -1)), l.mark());
    }

    @Test void theMarkDoesNotSkipABatchThatFailed() {
        ChestLedger l = new ChestLedger(mark(0, Map.of()));
        l.moved("iron", -16);
        Row one = l.take().orElseThrow();
        l.moved("gold", 2);
        Row two = l.take().orElseThrow();
        l.confirmed(two.seq());
        assertEquals(mark(0, Map.of("iron", -16, "gold", 2)), l.mark());
        assertEquals(List.of(one), l.unconfirmed());
        l.confirmed(one.seq());
        assertEquals(mark(2, Map.of()), l.mark());
    }

    /** Cortar en cualquier momento y corregir deja el cofre como dice la base, que es lo que tienen las máquinas. */
    @Test void anyCutEndsWhereTheBaseSays() {
        Random r = new Random(5);
        String[] items = {"iron", "gold", "coal"};
        for (int run = 0; run < 10_000; run++) {
            Map<String, Integer> chest = new HashMap<>();
            ChestLedger l = new ChestLedger(mark(0, Map.of()));
            Map<String, Integer> savedChest = Map.of();
            ChestMark savedMark = l.mark();
            Map<Long, Row> base = new HashMap<>();
            List<Row> sent = new ArrayList<>();
            List<Long> answers = new ArrayList<>();
            int steps = r.nextInt(40);
            for (int i = 0; i < steps; i++) {
                switch (r.nextInt(6)) {
                    case 0, 1 -> {
                        String item = items[r.nextInt(3)];
                        int n = r.nextInt(33) - 16;
                        chest.merge(item, n, Integer::sum);
                        l.moved(item, n);
                    }
                    case 2 -> l.take().ifPresent(sent::add);
                    case 3 -> { // la base guarda, a veces repite y a veces una falla y va detrás de otra
                        if (!sent.isEmpty()) {
                            int which = r.nextInt(sent.size());
                            Row x = r.nextInt(4) == 0 ? sent.get(which) : sent.remove(which);
                            base.put(x.seq(), x);
                            answers.add(x.seq());
                        }
                    }
                    case 4 -> {
                        if (!answers.isEmpty()) l.confirmed(answers.removeFirst());
                    }
                    default -> {
                        savedChest = Map.copyOf(chest);
                        savedMark = ChestMark.decode(l.mark().encode());
                    }
                }
            }
            Map<String, Integer> after = new HashMap<>(savedChest);
            ChestLedger.correction(savedMark, List.copyOf(base.values())).forEach((k, n) -> after.merge(k, n, Integer::sum));
            for (String item : items) {
                int said = base.values().stream().mapToInt(x -> x.net().getOrDefault(item, 0)).sum();
                assertEquals(said, after.getOrDefault(item, 0), "historia " + run + ", " + item);
            }
        }
    }

    @Test void theMarkSurvivesBeingWritten() {
        ChestMark m = mark(7, Map.of("aGk+/w==", -16, "b3Rybw==", 3));
        assertEquals(m, ChestMark.decode(m.encode()));
        assertEquals(mark(0, Map.of()), ChestMark.decode(mark(0, Map.of()).encode()));
        for (String bad : new String[]{null, "", "x", "{}", "{\"id\":\"no\"}", m.encode().substring(0, 40)}) {
            assertNull(ChestMark.decode(bad), String.valueOf(bad));
        }
    }
}
