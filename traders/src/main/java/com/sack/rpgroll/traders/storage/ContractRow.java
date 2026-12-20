package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/**
 * La última vez que un jugador aceptó un encargo. Los tiempos, en milisegundos.
 *
 * @param contract id del encargo, {@code <plantilla>_<variante>}
 * @param board    el tablero donde lo aceptó
 * @param closedAt 0 = sigue activo
 */
public record ContractRow(UUID player, String contract, String board, ContractState state, long acceptedAt,
                          long deadline, long closedAt) {

    public ContractRow closed(ContractState state, long now) {
        return new ContractRow(player, contract, board, state, acceptedAt, deadline, now);
    }
}
