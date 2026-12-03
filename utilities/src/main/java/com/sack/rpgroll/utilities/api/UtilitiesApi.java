package com.sack.rpgroll.utilities.api;

import com.sack.rpgroll.utilities.storage.ModuleMigrations;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** API pública; se obtiene del ServicesManager (ServicePriority.Normal). */
public interface UtilitiesApi {
    void registerDevice(Plugin owner, DeviceType type);        // lanza IllegalArgumentException si hay id duplicado
    /** Una máquina de recetas: la base crea su tipo, con su proceso, su menú, sus mejoras y sus caras. Mismo aviso. */
    void registerMachine(Plugin owner, MachineSpec spec);
    /**
     * Un archivo con las secciones {@code recipes} y {@code machines}, como recipes.yml. Se lee cuando el servidor termina
     * de cargar y en cada {@code /rpgu reload}; si ya cargó, en la vuelta siguiente del hilo principal.
     */
    void registerRecipes(Plugin owner, File file);
    /** Los textos de la expansión; mejor antes que sus dispositivos. */
    void registerTexts(Plugin owner, ExpansionTexts texts);
    CompletableFuture<Void> registerMigrations(ModuleMigrations m);
    void registerMenuSection(Plugin owner, MenuSection s);
    Optional<DeviceType> type(String id);
    Optional<ItemStack> createItem(String id, int amount);
    Optional<String> idOf(ItemStack item);
    Optional<DeviceView> deviceAt(Block block);
}
