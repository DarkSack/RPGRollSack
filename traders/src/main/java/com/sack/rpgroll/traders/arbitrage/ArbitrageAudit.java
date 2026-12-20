package com.sack.rpgroll.traders.arbitrage;

import com.sack.rpgroll.traders.registry.EconomySettings;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Busca vueltas con ganancia y, con {@code arbitrage.on-cycle: disable}, corta las que haya. Todos sus métodos van en el
 * hilo principal; solo la búsqueda sale de él.
 */
public final class ArbitrageAudit {

    /** Con los precios mal puestos puede haber cientos: con las primeras basta para empezar a corregir. */
    public static final int SHOWN = 10;

    private final Supplier<List<Edge>> collect;
    private final Executor async;
    private final Executor main;
    private final Supplier<EconomySettings> settings;
    private final Logger log;
    private volatile Set<String> disabled = Set.of();
    private int lastRun;

    /** @param collect todas las aristas; se llama en el hilo principal */
    public ArbitrageAudit(Supplier<List<Edge>> collect, Executor async, Executor main,
                          Supplier<EconomySettings> settings, Logger log) {
        this.collect = collect;
        this.async = async;
        this.main = main;
        this.settings = settings;
        this.log = log;
    }

    /** Las vueltas que hay, contando los intercambios ya cortados: así se sabe por qué lo están. */
    public void run(Consumer<List<Cycle>> done) {
        int run = ++lastRun;
        List<Edge> edges;
        try {
            edges = collect.get();
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return;
        }
        boolean disable = settings.get().disableCycles();
        async.execute(() -> {
            try {
                List<Cycle> cycles = ArbitrageDetector.find(edges);
                Set<String> cut = disable ? cut(edges, cycles) : Set.of();
                main.execute(() -> {
                    if (run == lastRun) { // si se pidió otra después, los datos de esta ya son viejos
                        apply(cut);
                    }
                    done.accept(cycles);
                });
            } catch (RuntimeException e) {
                failed(e);
            }
        });
    }

    private void failed(Throwable e) {
        log.log(Level.WARNING, "No se pudo buscar arbitraje", e);
    }

    private void apply(Set<String> cut) {
        if (!cut.isEmpty() && !cut.equals(disabled)) {
            log.warning("✘ Intercambios desactivados por dejar ganancia sin fin: " + String.join(", ",
                    cut.stream().sorted().toList()) + ".");
        }
        disabled = cut;
    }

    /** De cada vuelta, el último intercambio: el que paga. Se repite porque al quitar uno pueden aparecer otras. */
    private static Set<String> cut(List<Edge> edges, List<Cycle> cycles) {
        Set<String> cut = new HashSet<>();
        for (List<Cycle> left = cycles; !left.isEmpty();
             left = ArbitrageDetector.find(edges.stream().filter(e -> !cut(cut, e)).toList())) {
            for (Cycle c : left) {
                if (c.steps().stream().noneMatch(s -> cut(cut, s.edge()))) {
                    cut.add(c.steps().reversed().stream().map(s -> s.edge().tradeKey()).filter(Objects::nonNull)
                            .findFirst().orElseThrow());
                }
            }
        }
        return Set.copyOf(cut);
    }

    private static boolean cut(Set<String> cut, Edge e) {
        return e.tradeKey() != null && cut.contains(e.tradeKey());
    }

    /** Claves {@code comerciante/intercambio} que no se ofrecen. */
    public Set<String> disabled() {
        return disabled;
    }

    /** Nada desactivado, y lo que se esté buscando ya no cuenta. */
    public void clear() {
        lastRun++;
        disabled = Set.of();
    }

    /** El aviso de consola al arrancar y al recargar. */
    public void warn(Collection<Cycle> cycles) {
        cycles.stream().limit(SHOWN).forEach(c -> {
            OptionalInt laps = c.laps();
            log.warning("• Arbitraje: cada vuelta deja un +" + CycleText.percent(c) + " %"
                    + (laps.isPresent() ? " (se agota tras repetirla " + laps.getAsInt() + " veces)" : "") + ":\n    "
                    + String.join("\n    ", CycleText.steps(c)));
        });
        if (cycles.size() > SHOWN) {
            log.warning("• Arbitraje: y " + (cycles.size() - SHOWN) + " vueltas más.");
        }
    }
}
