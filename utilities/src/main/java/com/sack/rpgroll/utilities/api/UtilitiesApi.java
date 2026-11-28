package com.sack.rpgroll.utilities.api;

import com.sack.rpgroll.utilities.storage.ModuleMigrations;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** API pública; se obtiene del ServicesManager (ServicePriority.Normal). */
public interface UtilitiesApi {
    void registerDevice(Plugin owner, DeviceType type);        // lanza IllegalArgumentException si hay id duplicado
    CompletableFuture<Void> registerMigrations(ModuleMigrations m);
    void registerMenuSection(Plugin owner, MenuSection s);
    Optional<DeviceType> type(String id);
    Optional<ItemStack> createItem(String id, int amount);
    Optional<String> idOf(ItemStack item);
    Optional<DeviceView> deviceAt(Block block);
}
