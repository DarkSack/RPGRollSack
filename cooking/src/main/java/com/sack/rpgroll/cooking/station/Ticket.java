package com.sack.rpgroll.cooking.station;

import java.util.UUID;

/** De qué pedido en cadena es una tanda, y en qué despensa vive ese pedido. */
public record Ticket(UUID chain, int x, int y, int z) {
}
