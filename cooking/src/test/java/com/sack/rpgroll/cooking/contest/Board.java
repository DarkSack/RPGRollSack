package com.sack.rpgroll.cooking.contest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Una base en memoria que puede fallar. */
public final class Board implements ContestStore {

    public Contest last;
    public List<Prize> prizes = List.of();
    public final Set<String> given = new HashSet<>();
    public boolean broken;
    /** Lo que tarda en cerrar un concurso; null, nada. */
    public CompletableFuture<Boolean> slow;

    private <T> CompletableFuture<T> answer(T value) {
        return broken ? CompletableFuture.failedFuture(new IllegalStateException("rota")) : CompletableFuture.completedFuture(value);
    }

    @Override
    public CompletableFuture<Loaded> load() {
        return answer(new Loaded(last, prizes));
    }

    @Override
    public CompletableFuture<Void> start(Contest contest) {
        last = contest;
        return answer(null);
    }

    @Override
    public CompletableFuture<Void> enter(UUID contest, Contest.Entry entry) {
        return answer(null);
    }

    @Override
    public CompletableFuture<Boolean> finish(Contest contest) {
        return slow != null ? slow : answer(true);
    }

    @Override
    public CompletableFuture<Boolean> rewarded(UUID contest, UUID player) {
        return answer(broken || given.add(contest + " " + player));
    }
}
