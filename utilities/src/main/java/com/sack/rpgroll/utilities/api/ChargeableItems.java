package com.sack.rpgroll.utilities.api;

import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Ítems que guardan energía (RE) en la base, por el UUID de su reserva; se obtiene del ServicesManager. Todo se llama
 * desde el hilo principal y trabaja sobre una caché en memoria que se vuelca sola. Dos copias de un ítem con el mismo
 * UUID comparten la reserva: ninguna copia crea energía.
 * <p>
 * Un ítem cargable lleva en el PDC {@code rpgroll_utilities:id=<id registrado con registerType>} y
 * {@code rpgroll_utilities:charge=<UUID>}, un UUID nuevo por ítem creado. Una reserva que aún no está en caché no se
 * toca: {@link #insert} y {@link #extract} devuelven 0 y piden cargarla.
 */
public interface ChargeableItems {
    /** Declara un ítem cargable y su capacidad en RE (mayor que 0). Al habilitar, antes de usarlo. */
    void registerType(String itemId, long capacity);

    /** El UUID de la reserva; vacío si el ítem no es cargable. Ver el ítem pide cargar su reserva. */
    Optional<UUID> idOf(ItemStack item);

    /** RE que admite el ítem; 0 si no es cargable. */
    long capacity(ItemStack item);

    /** La carga, leyéndola de la base si no está en caché; se completa en el hilo principal. */
    CompletableFuture<Long> stored(UUID id);

    /** La carga en caché; 0 si aún no se cargó (y pide cargarla). */
    long cachedStored(UUID id);

    /**
     * Mete hasta {@code amount} RE; devuelve cuántos entraron. El UUID tiene que haberse visto con {@link #idOf} desde
     * el arranque (de ahí sale su capacidad) y su carga tiene que haber llegado; si no, devuelve 0 y no se pierde nada.
     */
    long insert(UUID id, long amount, boolean simulate);

    /**
     * Saca hasta {@code amount} RE; devuelve cuántos salieron. Como {@link #insert}: sin ver el UUID con {@link #idOf}
     * desde el arranque o sin su carga en caché, devuelve 0 y no se pierde nada.
     */
    long extract(UUID id, long amount, boolean simulate);
}
