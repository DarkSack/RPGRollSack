package com.sack.rpgroll.common.crop;

import com.sack.rpgroll.common.integration.ProviderFailures;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Un plugin con cultivos propios, que no son los del juego. Se publica en el {@code ServicesManager} de Bukkit
 * ({@link #register}); puede haber varios. Lo leen las máquinas y los trabajadores que cosechan. Solo hilo principal, con el
 * chunk cargado. Desde la Lib 1.1.22.
 */
public interface CropAdapter {

    /**
     * @param id   el del cultivo, como {@code tomato}
     * @param ripe si se puede cosechar ya
     */
    record State(String id, boolean ripe) {
    }

    /** El cultivo de ese bloque. Se pregunta a menudo: tiene que ser rápido. */
    Optional<State> at(Block block);

    /**
     * Lo cosecha y lo deja plantado otra vez.
     *
     * @param owner en nombre de quién, y entonces se miran las protecciones; null si quien llama ya las miró
     * @return lo que dio, sin soltarlo en el suelo; nada si no estaba maduro o no se puede
     */
    List<ItemStack> harvest(Block block, Player owner);

    static void register(Plugin owner, CropAdapter source) {
        Bukkit.getServicesManager().register(CropAdapter.class, source, owner, ServicePriority.Normal);
    }

    /** El cultivo de ese bloque, del primer plugin que responda. */
    static Optional<State> find(Block block) {
        return ask(source -> source.at(block));
    }

    /** {@link #harvest} en el plugin que tenga ese bloque. */
    static List<ItemStack> reap(Block block, Player owner) {
        return ask(source -> source.at(block).map(state -> source.harvest(block, owner))).orElse(List.of());
    }

    /** Uno que falla se salta, y queda en el log la primera vez. */
    private static <T> Optional<T> ask(Function<CropAdapter, Optional<T>> question) {
        for (RegisteredServiceProvider<CropAdapter> p : Bukkit.getServicesManager().getRegistrations(CropAdapter.class)) {
            try {
                Optional<T> answer = question.apply(p.getProvider());
                if (answer.isPresent()) {
                    return answer;
                }
            } catch (RuntimeException | LinkageError failure) {
                ProviderFailures.log(p.getPlugin(), "cultivos", failure);
            }
        }
        return Optional.empty();
    }
}
