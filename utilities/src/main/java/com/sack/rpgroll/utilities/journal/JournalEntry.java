package com.sack.rpgroll.utilities.journal;

/** Una fila de {@code u_journal}. */
public record JournalEntry(long id, String kind, String payload, String status, long createdAt) {
}
