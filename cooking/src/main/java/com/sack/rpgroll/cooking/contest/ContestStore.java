package com.sack.rpgroll.cooking.contest;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Donde se guardan los concursos. Los futuros acaban en cualquier hilo. */
public interface ContestStore {

    /** Un premio que aún no se ha dado. */
    record Prize(UUID contest, UUID player, String dish, int quality, int place) {
    }

    /** @param last el más reciente, o null si nunca hubo ninguno */
    record Loaded(Contest last, List<Prize> prizes) {
    }

    CompletableFuture<Loaded> load();

    CompletableFuture<Void> start(Contest contest);

    CompletableFuture<Void> enter(UUID contest, Contest.Entry entry);

    /** Lo cierra y apunta el puesto de cada uno. @return si lo cerró esta vez */
    CompletableFuture<Boolean> finish(Contest contest);

    /** @return si no se había dado todavía: solo entonces se da */
    CompletableFuture<Boolean> rewarded(UUID contest, UUID player);
}
