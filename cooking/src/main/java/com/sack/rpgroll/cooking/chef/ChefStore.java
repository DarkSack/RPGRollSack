package com.sack.rpgroll.cooking.chef;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Donde se guardan los cocineros. Los futuros acaban en cualquier hilo. */
public interface ChefStore {

    /** Uno nuevo si no estaba. */
    CompletableFuture<Chef> load(UUID player);

    CompletableFuture<Void> save(UUID player, Chef chef);
}
