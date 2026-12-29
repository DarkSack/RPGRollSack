package com.sack.rpgroll.utilities.api;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.storage.ModuleMigrations;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** API pública; se obtiene del ServicesManager (ServicePriority.Normal). */
public interface UtilitiesApi {
    void registerDevice(Plugin owner, DeviceType type);        // lanza IllegalArgumentException si hay id duplicado
    /** Una máquina de recetas: la base crea su tipo, con su proceso, su menú, sus mejoras y sus caras. Mismo aviso. */
    void registerMachine(Plugin owner, MachineSpec spec);
    /**
     * Un archivo con las secciones {@code recipes} y {@code machines}, como recipes.yml. Se lee cuando el servidor termina
     * de cargar y en cada {@code /rpgu reload}; si ya cargó, en la vuelta siguiente del hilo principal. Si está en la
     * carpeta del plugin y su jar lo trae en la misma ruta, se copia si falta y recibe lo nuevo de cada versión del jar.
     */
    void registerRecipes(Plugin owner, File file);
    /**
     * Los bloques de la carpeta {@code blocks/} del plugin, un archivo por bloque; los que trae su jar se copian la
     * primera vez y reciben lo nuevo de cada versión. Cada máquina se registra como con {@link #registerMachine} y sus recetas se leen como las de
     * {@link #registerRecipes}. Va en {@code onEnable}. Los multiplicadores salen de {@code blocks} en su config.yml.
     */
    void registerBlocks(Plugin owner);
    /** Los textos de la expansión; mejor antes que sus dispositivos. */
    void registerTexts(Plugin owner, ExpansionTexts texts);
    CompletableFuture<Void> registerMigrations(ModuleMigrations m);
    void registerMenuSection(Plugin owner, MenuSection s);
    Optional<DeviceType> type(String id);
    Optional<ItemStack> createItem(String id, int amount);
    Optional<String> idOf(ItemStack item);
    Optional<DeviceView> deviceAt(Block block);
    /** La base de datos de Utilities, para lo que guarde la expansión; sus tablas, con {@link #registerMigrations}. */
    UtilitiesStorage storage();
    /**
     * Un ítem de la expansión que no es un bloque: vale como resultado de una receta de mesa y en {@code /rpgu give} y
     * {@code /dar}. {@code factory} crea uno nuevo cada vez, con {@code rpgroll_utilities:id=<id>} en su PDC. Lanza
     * IllegalArgumentException si el id ya existe.
     */
    void registerItem(Plugin owner, String id, Supplier<ItemStack> factory);
    /** Si {@code owner} le dio su confianza a {@code who} con {@code /rpgu trust}. */
    boolean trusts(UUID owner, UUID who);
    /**
     * Hilo principal: pasa el inventario de un dispositivo a las máquinas y las tuberías pegadas a él, por sus seis caras y
     * con las reglas de siempre (dueños, caras y filtros del otro). De un tipo con el inventario de una máquina
     * ({@link com.sack.rpgroll.utilities.machine.WorkMachine}), solo lo terminado y por sus caras de salida. Devuelve cuántos
     * ítems salieron.
     */
    int push(DeviceView device);
    /** El fluido que es ese bloque del mundo (agua, lava), si está en fluids.yml. */
    Optional<String> fluidOf(org.bukkit.Material block);
    /** El fluido que lleva ese cubo, si está en fluids.yml. */
    Optional<String> fluidIn(ItemStack bucket);
    /** Las recetas de las máquinas, también las importadas del juego. Se piden en cada uso: cambian con {@code /rpgu reload}. */
    MachineRecipes machineRecipes();
    /** Pasa de la clave de una receta a su ítem y al revés. */
    RecipeItems recipeItems();
    /** Los cofres del juego: lo que entra o sale por aquí se guarda con los dispositivos y no se pierde ni se duplica en un corte. */
    ChestStore chests();
    /** El nombre de un fluido en ese idioma (es, en, pt_BR); su id si ya no está en fluids.yml. */
    String fluidName(String fluid, String locale);
}
