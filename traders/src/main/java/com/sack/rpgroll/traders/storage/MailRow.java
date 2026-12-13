package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/** Algo pendiente de entregar a un jugador. {@code id} lo pone la base (0 al crear). */
public record MailRow(long id, UUID player, byte[] items, String currency, double money, String reason,
                      long createdAt) {
}
