package com.sack.rpgroll.traders.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

class QuoteBookTest {

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-13T12:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    final MutableClock clock = new MutableClock();
    final QuoteBook book = new QuoteBook(clock, Duration.ofSeconds(30));
    final UUID player = UUID.randomUUID();

    @Test
    void consumeTwiceReturnsEmptySecondTime() {
        Quote q = book.issue(player, "cave_goblin", "cave_goblin_iron", 2, 0);
        assertEquals(q, book.consume(q.id(), player).orElseThrow());
        assertTrue(book.consume(q.id(), player).isEmpty());
    }

    @Test
    void expiredQuoteIsEmpty() {
        Quote q = book.issue(player, "cave_goblin", "cave_goblin_iron", 1, 0);
        clock.now = clock.now.plusSeconds(31);
        assertTrue(book.consume(q.id(), player).isEmpty());
    }

    @Test
    void otherPlayerCannotConsume() {
        Quote q = book.issue(player, "cave_goblin", "cave_goblin_iron", 1, 0);
        assertTrue(book.consume(q.id(), UUID.randomUUID()).isEmpty());
        assertTrue(book.consume(q.id(), player).isPresent());
    }
}
