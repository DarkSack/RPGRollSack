package com.sack.rpgroll.utilities.api;

import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.SqlWork;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.CompletableFuture;

/**
 * La base de datos de Utilities para las expansiones que guardan algo propio. Todo el trabajo corre en el único hilo de la
 * base; los futuros se completan en ese hilo, no en el principal.
 */
public interface UtilitiesStorage {

    /**
     * Lo que una expansión guarda en la misma transacción que los dispositivos: así lo que pasa de su lado a un
     * dispositivo, o al revés, está en uno de los dos después de una caída. Todo se llama en el hilo principal.
     */
    interface Companion {
        /** Si hay algo que guardar. */
        boolean pending();

        /** Una copia de lo pendiente, que se da por guardado; null si no hay nada. Corre en el hilo de la base. */
        SqlWork<Void> take();

        /** Terminó un {@link #take}, en el mismo orden; con {@code failure}, no se guardó nada suyo y hay que repetirlo. */
        void done(Throwable failure);
    }

    Dialect dialect();

    /** Todo o nada. */
    <T> CompletableFuture<T> transaction(SqlWork<T> work);

    /**
     * Pone el acompañante de una expansión; null lo quita. No se quita solo al apagarse ella: en su {@code onDisable}
     * tiene que llamar a {@link #flush} y después quitarlo.
     */
    void companion(Plugin owner, Companion companion);

    /** Ese dispositivo cambió junto con algo del acompañante: se guardan a la vez. */
    void moved(DeviceView device);

    /** Hilo principal: guarda ya los acompañantes y los dispositivos de {@link #moved}, sin esperar al volcado. */
    void flush();
}
