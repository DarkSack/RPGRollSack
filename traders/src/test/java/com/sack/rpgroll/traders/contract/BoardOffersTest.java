package com.sack.rpgroll.traders.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.contract.BoardOffers.Offer;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.util.Periods;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

class BoardOffersTest {

    static final UUID ALICE = new UUID(0, 1);
    static final UUID BOB = new UUID(0, 2);

    final MutableClock clock = new MutableClock(); // domingo 13
    final BoardOffers offers = new BoardOffers(new Periods(clock, ZoneOffset.UTC));

    /** Ocho plantillas diarias y tres semanales de dos variantes, y una especial. */
    static ContractSettings settings(String board) {
        StringBuilder yaml = new StringBuilder("boards: { b: { " + board + ", templates: [");
        StringBuilder templates = new StringBuilder("templates:\n");
        for (String id : List.of("d1", "d2", "d3", "d4", "d5", "d6", "d7", "d8", "w1", "w2", "w3", "s1")) {
            yaml.append(id).append(", ");
            String slot = id.startsWith("d") ? "daily" : id.startsWith("w") ? "weekly" : "special";
            templates.append("  ").append(id).append(": { type: DELIVERY, duration: 1h, slot: ").append(slot)
                    .append(", reward: { money: 1 }, variants: { x: { name: x, item: wheat, amount: 1 },")
                    .append(" y: { name: y, item: wheat, amount: 2 } } }\n");
        }
        return Settings.contracts(yaml + "] } }\n" + templates);
    }

    static BoardDef board(ContractSettings s) {
        return s.boards().get("b");
    }

    List<Offer> offers(ContractSettings s, UUID player, int rerolls) {
        return offers.offers(board(s), s, player, rerolls, c -> true);
    }

    static List<String> ids(List<Offer> offers, Slot slot) {
        return offers.stream().map(Offer::contract).filter(c -> c.slot() == slot).map(ContractDef::id).toList();
    }

    @Test
    void theSameForEveryoneAndAfterARestart() {
        ContractSettings s = settings("daily: 3, weekly: 1, special-chance: 0");
        List<Offer> alice = offers(s, ALICE, 0);
        assertEquals(alice, offers(s, BOB, 0));
        assertEquals(alice, new BoardOffers(new Periods(clock, ZoneOffset.UTC)).offers(board(s), s, BOB, 0, c -> true));
        assertEquals(3, ids(alice, Slot.DAILY).size());
        assertEquals(1, ids(alice, Slot.WEEKLY).size());
        assertEquals(Instant.parse("2026-12-13T00:00:00Z"), alice.getFirst().since());
        assertEquals(Instant.parse("2026-12-14T00:00:00Z"), alice.getFirst().until());
        assertEquals(Instant.parse("2026-12-07T00:00:00Z"), alice.getLast().since());
    }

    @Test
    void eachSlotChangesWithItsPeriod() {
        ContractSettings s = settings("daily: 3, weekly: 1, special-chance: 0");
        clock.advance(Duration.ofDays(1)); // lunes
        Set<List<String>> daily = new HashSet<>();
        Set<List<String>> weekly = new HashSet<>();
        for (int i = 0; i < 7; i++) {
            daily.add(ids(offers(s, ALICE, 0), Slot.DAILY));
            weekly.add(ids(offers(s, ALICE, 0), Slot.WEEKLY));
            clock.advance(Duration.ofDays(1));
        }
        assertTrue(daily.size() > 4, daily.toString());
        assertEquals(1, weekly.size());
    }

    @Test
    void neverTwoOfTheSameTemplate() {
        ContractSettings s = settings("daily: 7, weekly: 3, special-chance: 1");
        for (int i = 0; i < 200; i++) {
            List<String> templates = offers(s, ALICE, 0).stream().map(o -> o.contract().template()).toList();
            assertEquals(11, templates.size());
            assertEquals(11, new HashSet<>(templates).size());
            clock.advance(Duration.ofDays(1));
        }
    }

    @Test
    void aRerollChangesOnlyTheDailyOnesOfThatPlayer() {
        ContractSettings s = settings("daily: 3, weekly: 1, special-chance: 1");
        List<Offer> before = offers(s, ALICE, 0);
        List<Offer> after = offers(s, ALICE, 1);
        assertNotEquals(ids(before, Slot.DAILY), ids(after, Slot.DAILY));
        assertEquals(ids(before, Slot.WEEKLY), ids(after, Slot.WEEKLY));
        assertEquals(ids(before, Slot.SPECIAL), ids(after, Slot.SPECIAL));
        assertNotEquals(ids(after, Slot.DAILY), ids(offers(s, ALICE, 2), Slot.DAILY));
        assertNotEquals(ids(after, Slot.DAILY), ids(offers(s, BOB, 1), Slot.DAILY));
        assertEquals(before, offers(s, BOB, 0));
    }

    /** Volver a sortear se paga: no puede devolver lo mismo que ya había. */
    @Test
    void aRerollNeverBringsBackWhatThePlayerAlreadySaw() {
        ContractSettings s = settings("daily: 5, weekly: 0, special-chance: 0");
        for (int day = 0; day < 100; day++) {
            Set<String> seen = new HashSet<>();
            for (int rerolls = 0; rerolls < 2; rerolls++) {
                List<String> now = ids(offers(s, ALICE, rerolls), Slot.DAILY);
                assertEquals(5, now.size());
                for (String id : now) {
                    assertTrue(seen.add(id), id + " otra vez, día " + day);
                }
            }
            clock.advance(Duration.ofDays(1));
        }
    }

    /** Si ya se vio todo se repite, que es mejor que pagar por un tablero vacío; y nunca dos de la misma plantilla. */
    @Test
    void whenEverythingWasSeenItRepeats() {
        ContractSettings s = settings("daily: 7, weekly: 0, special-chance: 0");
        for (int rerolls = 0; rerolls < 6; rerolls++) {
            List<Offer> now = offers(s, ALICE, rerolls);
            assertEquals(7, now.size());
            assertEquals(7, now.stream().map(o -> o.contract().template()).distinct().count());
        }
    }

    @Test
    void fewerTemplatesThanPlaces() {
        ContractSettings s = settings("daily: 2, weekly: 7, special-chance: 0");
        assertEquals(3, ids(offers(s, ALICE, 0), Slot.WEEKLY).size());
    }

    @Test
    void whatCannotBeDoneIsNotDrawn() {
        ContractSettings s = settings("daily: 7, weekly: 1, special-chance: 1");
        Predicate<ContractDef> usable = c -> c.template().equals("d4") && c.variant().equals("y");
        assertEquals(List.of("d4_y"), offers.offers(board(s), s, ALICE, 0, usable).stream()
                .map(o -> o.contract().id()).toList());
    }

    @Test
    void rarityAndSpecialChance() {
        String v = "{ type: DELIVERY, duration: 1h, rarity: %s, reward: { money: 1 }, variants: { v: { name: n, item: wheat, amount: 1 } } }";
        ContractSettings s = Settings.contracts("weights: { common: 60, rare: 10, nunca: 0 }\n"
                + "boards: { b: { daily: 1, weekly: 0, special-chance: 0.15, templates: [c, r, n, s] } }\ntemplates:\n"
                + "  c: " + v.formatted("common") + "\n  r: " + v.formatted("rare") + "\n  n: " + v.formatted("nunca")
                + "\n  s: " + v.formatted("common").replace("rarity", "slot: special, rarity") + "\n");
        int rare = 0;
        int special = 0;
        for (int i = 0; i < 10_000; i++) {
            List<Offer> now = offers(s, ALICE, 0);
            assertEquals(1, ids(now, Slot.DAILY).size());
            assertNotEquals("n_v", now.getFirst().contract().id());
            rare += now.getFirst().contract().id().equals("r_v") ? 1 : 0;
            special += now.size() - 1;
            clock.advance(Duration.ofDays(1));
        }
        assertTrue(rare > 1200 && rare < 1700, "" + rare);
        assertTrue(special > 1350 && special < 1650, "" + special);
    }
}
