package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.Specialty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los cocineros que hacen falta ahora: los conectados, y los que se fueron con algo al fuego hasta que se guarda lo suyo. Todo en el
 * hilo del servidor.
 */
public final class ChefService {

    /** Cada cuántos ticks se llama a {@link #tick()}. */
    public static final int PERIOD = 1200;
    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    /** Lo que cambió al acabar una tanda, para contárselo a quien la encargó. */
    public interface Listener {
        void leveled(UUID player, int level);

        void mastered(UUID player, String dish, int rank);

        void challenged(UUID player, Challenge challenge);
    }

    private static final class Entry {
        /** Null mientras no llega. */
        private Chef chef;
        private boolean loading;
        private boolean online;
        private boolean dirty;
        private boolean saving;
        /** Lo que pasó antes de que llegara. */
        private final List<Consumer<Chef>> waiting = new ArrayList<>();
    }

    private final ChefStore store;
    private final Supplier<Unlocks> unlocks;
    private final Executor main;
    private final Listener listener;
    private final Map<UUID, Entry> entries = new HashMap<>();
    private boolean warned;

    /** @param main vuelve al hilo del servidor */
    public ChefService(ChefStore store, Supplier<Unlocks> unlocks, Executor main, Listener listener) {
        this.store = store;
        this.unlocks = unlocks;
        this.main = main;
        this.listener = listener;
    }

    public ChefRules rules() {
        return unlocks.get().rules();
    }

    public Unlocks unlocks() {
        return unlocks.get();
    }

    public void join(UUID player) {
        Entry entry = entries.computeIfAbsent(player, id -> new Entry());
        entry.online = true; // antes de cargar: al llegar, a quien no está se le suelta
        load(player, entry);
    }

    public void quit(UUID player) {
        Entry entry = entries.get(player);
        if (entry != null) {
            entry.online = false;
            settle(player, entry);
        }
    }

    /** Vacío si aún no ha llegado o la base no responde. */
    public Optional<Chef> chef(UUID player) {
        return Optional.ofNullable(entries.get(player)).map(e -> e.chef);
    }

    /**
     * Acabó una tanda suya, esté o no.
     *
     * @param id      lo que salió
     * @param quality su calidad, por su posición
     * @param bonus   lo que multiplica la experiencia
     */
    public void cooked(UUID player, String id, boolean edible, int steps, int quality, double bonus) {
        Entry entry = entry(player);
        change(player, entry, chef -> {
            Unlocks known = unlocks.get();
            ChefRules now = known.rules();
            List<Challenge> done = known.done(chef);
            int level = now.level(chef.xp);
            int rank = now.rank(chef.dish(id).cooked());
            chef.cooked(id, quality, now.gain(chef, id, edible, steps, bonus), now.last());
            if (now.level(chef.xp) > level) {
                listener.leveled(player, now.level(chef.xp));
            }
            if (now.rank(chef.dish(id).cooked()) > rank) {
                listener.mastered(player, id, now.rank(chef.dish(id).cooked()));
            }
            known.done(chef).stream().filter(c -> !done.contains(c)).forEach(c -> listener.challenged(player, c));
        });
        settle(player, entry);
    }

    /** Acabó una tanda una máquina suya: da experiencia, pero no cuenta para la maestría ni para los desafíos. */
    public void automated(UUID player, String id, boolean edible, int steps, double share) {
        Entry entry = entry(player);
        change(player, entry, chef -> {
            ChefRules now = rules();
            int level = now.level(chef.xp);
            chef.learned(id, now.gain(chef, id, edible, steps, share), now.last());
            if (now.level(chef.xp) > level) {
                listener.leveled(player, now.level(chef.xp));
            }
        });
        settle(player, entry);
    }

    /** @return false si ya la sabía, o si aún no ha llegado su perfil */
    public boolean learn(UUID player, String recipe) {
        Entry entry = entries.get(player);
        if (entry == null || entry.chef == null || !entry.chef.learned.add(recipe)) {
            return false;
        }
        entry.dirty = true;
        return true;
    }

    /** Quien llama comprueba el nivel y cobra. */
    public void specialize(UUID player, Specialty specialty) {
        change(player, entry(player), chef -> chef.specialty = specialty);
    }

    private void change(UUID player, Entry entry, Consumer<Chef> change) {
        if (entry.chef == null) {
            entry.waiting.add(change);
        } else {
            change.accept(entry.chef);
            entry.dirty = true;
        }
    }

    private Entry entry(UUID player) {
        Entry entry = entries.computeIfAbsent(player, id -> new Entry());
        load(player, entry);
        return entry;
    }

    private void load(UUID player, Entry entry) {
        if (entry.chef != null || entry.loading) {
            return;
        }
        entry.loading = true;
        store.load(player).whenCompleteAsync((chef, error) -> {
            entry.loading = false;
            if (error != null) {
                failed(error); // lo reintenta tick
                return;
            }
            entry.chef = chef;
            List<Consumer<Chef>> late = List.copyOf(entry.waiting);
            entry.waiting.clear();
            late.forEach(change -> change(player, entry, change));
            settle(player, entry);
        }, main);
    }

    /** Guarda y suelta a quien ya no está; a un conectado no le hace nada. */
    private void settle(UUID player, Entry entry) {
        if (entry.online || entry.saving || entry.loading) {
            return;
        }
        if (entry.dirty) {
            save(player, entry);
        } else if (entry.waiting.isEmpty()) {
            entries.remove(player);
        }
    }

    private void save(UUID player, Entry entry) {
        entry.dirty = false;
        entry.saving = true;
        store.save(player, entry.chef.copy()).whenCompleteAsync((done, error) -> {
            entry.saving = false;
            if (error != null) {
                entry.dirty = true;
                failed(error); // lo reintenta tick
                return;
            }
            warned = false;
            settle(player, entry);
        }, main);
    }

    private void failed(Throwable error) {
        if (!warned) {
            warned = true;
            LOG.log(Level.WARNING, "La base de datos de los cocineros no responde. Se sigue cocinando; lo ganado se guarda cuando vuelva.", error);
        }
    }

    /** Escribe lo que cambió y reintenta lo que falló. */
    public void tick() {
        Map.copyOf(entries).forEach((player, entry) -> {
            load(player, entry);
            if (entry.dirty && !entry.saving) {
                save(player, entry);
            }
        });
    }

    /** Se apaga: lo que queda por escribir va a la cola de la base, que se cierra después. */
    public void close() {
        entries.forEach((player, entry) -> {
            if (entry.chef != null && entry.dirty) {
                store.save(player, entry.chef.copy());
            }
        });
        entries.clear();
    }
}
