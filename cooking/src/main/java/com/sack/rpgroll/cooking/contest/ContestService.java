package com.sack.rpgroll.cooking.contest;

import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** El concurso de cocina: uno a la vez. Todo en el hilo del servidor. */
public final class ContestService {

    /** Cada cuántos ticks se llama a {@link #tick()}. */
    public static final int PERIOD = 20;
    /** Milisegundos entre intentos cuando la base falla. */
    static final long RETRY = 30_000;
    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    public enum Result { OK, NONE, NO_DISH, NOT_BETTER }

    /** Lo que ve el resto del servidor. */
    public interface Events {
        void started(Contest contest);

        void finished(Contest contest);

        boolean online(UUID player);

        /** Da el premio a quien está conectado. */
        void reward(ContestStore.Prize prize, List<String> commands);
    }

    private final ContestStore store;
    private final Supplier<Kitchen> kitchen;
    private final Supplier<Map<Integer, List<String>>> rewards;
    private final LongSupplier clock;
    private final Executor main;
    private final Events events;
    private Contest last;
    private final List<ContestStore.Prize> prizes = new ArrayList<>();
    private final Set<ContestStore.Prize> giving = new HashSet<>();
    private boolean loaded;
    private boolean closing;
    /** Hasta cuándo se deja en paz a una base que falló. */
    private long paused;

    /**
     * @param rewards las órdenes de cada puesto
     * @param main    vuelve al hilo del servidor
     */
    public ContestService(ContestStore store, Supplier<Kitchen> kitchen, Supplier<Map<Integer, List<String>>> rewards, LongSupplier clock, Executor main,
            Events events) {
        this.store = store;
        this.kitchen = kitchen;
        this.rewards = rewards;
        this.clock = clock;
        this.main = main;
        this.events = events;
        store.load().whenCompleteAsync((all, error) -> {
            if (error != null) {
                LOG.log(Level.SEVERE, "No se pudieron leer los concursos: no habrá hasta reiniciar.", error);
                return;
            }
            last = all.last();
            prizes.addAll(all.prizes());
            loaded = true;
        }, main);
    }

    /** La base respondió. */
    public boolean available() {
        return loaded;
    }

    public long now() {
        return clock.getAsLong();
    }

    /** El que está abierto. */
    public Optional<Contest> open() {
        return Optional.ofNullable(last).filter(c -> !c.closed());
    }

    /** El abierto o, si no hay, el último que hubo. */
    public Optional<Contest> last() {
        return Optional.ofNullable(last);
    }

    /** Quien llama comprueba el permiso. */
    public boolean start(String dish, long millis) {
        if (!loaded || open().isPresent() || millis <= 0
                || kitchen.get().content().item(dish).filter(Qualities::graded).map(CookItem::kind).filter(k -> k.edible()).isEmpty()) {
            return false;
        }
        long now = clock.getAsLong();
        last = new Contest(UUID.randomUUID(), dish, now, now + millis, false, List.of());
        log(store.start(last));
        events.started(last);
        return true;
    }

    private static void log(CompletableFuture<?> write) {
        write.whenComplete((done, error) -> {
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo guardar el concurso", error);
            }
        });
    }

    /** El hueco de la mochila con el mejor de esos platos, o -1. */
    private int best(PlayerInventory inventory, String dish) {
        ItemStack[] slots = inventory.getStorageContents();
        int best = -1;
        for (int i = 0; i < slots.length; i++) {
            if (kitchen.get().matcher().matches(slots[i], ItemRef.own(dish))
                    && (best < 0 || Qualities.of(slots[i]).compareTo(Qualities.of(slots[best])) > 0)) {
                best = i;
            }
        }
        return best;
    }

    /** La calidad del mejor que lleva encima. */
    public Optional<Quality> carried(Player player) {
        return open().map(c -> best(player.getInventory(), c.dish())).filter(slot -> slot >= 0)
                .map(slot -> Qualities.of(player.getInventory().getStorageContents()[slot]));
    }

    /** Entrega el mejor que lleva encima, que se queda en el concurso. */
    public Result enter(Player player) {
        Contest contest = open().filter(c -> !closing && clock.getAsLong() < c.ends()).orElse(null);
        if (contest == null) {
            return Result.NONE;
        }
        PlayerInventory inventory = player.getInventory();
        int slot = best(inventory, contest.dish());
        if (slot < 0) {
            return Result.NO_DISH;
        }
        ItemStack item = inventory.getStorageContents()[slot];
        int quality = Qualities.of(item).ordinal();
        if (contest.of(player.getUniqueId()).filter(e -> e.quality() >= quality).isPresent()) {
            return Result.NOT_BETTER;
        }
        ItemStack rest = item.clone();
        rest.setAmount(item.getAmount() - 1);
        inventory.setItem(slot, item.getAmount() == 1 ? null : rest);
        Contest.Entry entry = new Contest.Entry(player.getUniqueId(), player.getName(), quality, clock.getAsLong());
        contest.enter(entry);
        log(store.enter(contest.id(), entry));
        return Result.OK;
    }

    /** Lo cierra ya. Quien llama comprueba el permiso. */
    public boolean finish() {
        Contest contest = open().orElse(null);
        if (contest == null || closing) {
            return false;
        }
        closing = true;
        store.finish(contest).whenCompleteAsync((closed, error) -> {
            closing = false;
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo cerrar el concurso: se intentará otra vez", error);
                paused = clock.getAsLong() + RETRY;
                return;
            }
            contest.closed = true;
            if (closed) {
                for (int i = 0; i < contest.ranking().size(); i++) {
                    Contest.Entry e = contest.ranking().get(i);
                    prizes.add(new ContestStore.Prize(contest.id(), e.player(), contest.dish(), e.quality(), i + 1));
                }
                events.finished(contest);
            }
        }, main);
        return true;
    }

    public void tick() {
        if (!loaded || clock.getAsLong() < paused) {
            return;
        }
        open().filter(c -> clock.getAsLong() >= c.ends()).ifPresent(c -> finish());
        for (ContestStore.Prize prize : List.copyOf(prizes)) {
            List<String> commands = rewards.get().getOrDefault(prize.place(), List.of());
            if (commands.isEmpty()) {
                prizes.remove(prize); // ese puesto no tiene premio, ni lo tendrá si se le pone después
                log(store.rewarded(prize.contest(), prize.player()));
            } else if (events.online(prize.player()) && giving.add(prize)) {
                give(prize, commands);
            }
        }
    }

    /** Primero se apunta y después se da: si algo falla en medio, falta uno, pero nunca se da dos veces. */
    private void give(ContestStore.Prize prize, List<String> commands) {
        store.rewarded(prize.contest(), prize.player()).whenCompleteAsync((first, error) -> {
            giving.remove(prize);
            if (error != null) {
                LOG.log(Level.WARNING, "No se pudo apuntar un premio: se intentará otra vez", error);
                paused = clock.getAsLong() + RETRY;
                return;
            }
            prizes.remove(prize);
            if (first) {
                events.reward(prize, commands);
            }
        }, main);
    }
}
