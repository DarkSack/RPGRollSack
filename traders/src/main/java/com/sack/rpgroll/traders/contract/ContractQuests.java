package com.sack.rpgroll.traders.contract;

import java.util.Collection;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Lo que se le pide a RPGRoll-Quests: contar el progreso de los contratos que no son entregas. */
public interface ContractQuests {

    /** Sin Quests: solo hay entregas. */
    ContractQuests NONE = new ContractQuests() {
        @Override
        public boolean available() {
            return false;
        }

        @Override
        public void publish(Collection<ContractDef> contracts) {
        }

        @Override
        public void start(UUID player, ContractDef contract) {
        }

        @Override
        public void drop(UUID player, String questId) {
        }

        @Override
        public OptionalInt progress(UUID player, String questId) {
            return OptionalInt.empty();
        }

        @Override
        public OptionalLong completedAt(UUID player, String questId) {
            return OptionalLong.empty();
        }

        @Override
        public Set<String> active(UUID player) {
            return Set.of();
        }

        @Override
        public boolean alreadyThere(UUID player, ContractDef contract) {
            return false;
        }
    };

    /** Con un Quests de otra versión, solo entregas: no puede dejar a Traders a medio arrancar. */
    static ContractQuests orNone(Supplier<ContractQuests> source, Consumer<String> warn) {
        try {
            return source.get();
        } catch (RuntimeException | LinkageError e) {
            warn.accept("✘ No se pudo enlazar con RPGRoll-Quests; en los tableros solo saldrán entregas: " + e);
            return NONE;
        }
    }

    boolean available();

    /**
     * Registra una misión por contrato, salvo las entregas. Quests no sabe quitar una: la de un contrato borrado se
     * queda hasta reiniciar, sin que nadie pueda empezarla.
     */
    void publish(Collection<ContractDef> contracts);

    /** Desde cero, y guardado al momento. */
    void start(UUID player, ContractDef contract);

    void drop(UUID player, String questId);

    /** Vacío = no la tiene activa. */
    OptionalInt progress(UUID player, String questId);

    /** La última vez que la completó, en milisegundos. */
    OptionalLong completedAt(UUID player, String questId);

    /** Las misiones de contratos que tiene activas, y ninguna otra. */
    Set<String> active(UUID player);

    /** ¿Es un {@code EXPLORE} y el jugador ya está en el sitio? */
    boolean alreadyThere(UUID player, ContractDef contract);
}
