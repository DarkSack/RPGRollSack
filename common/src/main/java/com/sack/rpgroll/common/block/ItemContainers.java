package com.sack.rpgroll.common.block;

import com.sack.rpgroll.common.integration.ProviderFailures;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;

import java.util.Optional;

/**
 * Un plugin que tiene contenedores de objetos propios. Se publica en el {@code ServicesManager} de Bukkit
 * ({@link #register}); puede haber muchos a la vez, uno por plugin. Solo depende de RPGRoll-Lib, que es gratis.
 * <p>
 * Quien lo publica avisa además con {@link ItemContainerEvent} de los que aparecen y desaparecen.
 */
@FunctionalInterface
public interface ItemContainers {

    /** El que ocupa ese bloque. Se pregunta a menudo: tiene que ser rápido y no cargar chunks. Solo hilo principal. */
    Optional<ItemContainer> at(Block cell);

    static void register(Plugin owner, ItemContainers source) {
        Bukkit.getServicesManager().register(ItemContainers.class, source, owner, ServicePriority.Normal);
    }

    /** El del primer plugin que responda. Uno que falla se salta, y queda en el log la primera vez. */
    static Optional<ItemContainer> find(Block cell) {
        for (RegisteredServiceProvider<ItemContainers> p : Bukkit.getServicesManager().getRegistrations(ItemContainers.class)) {
            try {
                Optional<ItemContainer> found = p.getProvider().at(cell);
                if (found.isPresent()) {
                    return found;
                }
            } catch (RuntimeException | LinkageError failure) {
                ProviderFailures.log(p.getPlugin(), "contenedores", failure);
            }
        }
        return Optional.empty();
    }
}
