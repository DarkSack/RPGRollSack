package com.sack.rpgroll.crafting.station.runtime;

import org.bukkit.inventory.Inventory;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.sack.rpgroll.crafting.gui.StationMenus;
import com.sack.rpgroll.crafting.station.CustomStation;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import java.util.List;

/** Mantiene en memoria todas las {@link StationRuntime} activas del servidor, indexadas por ubicación. */
public class StationRuntimeRegistry {

    private final Map<String, StationRuntime> runtimes = new LinkedHashMap<>();
    private final Map<Inventory, StationRuntime> byInventory = new LinkedHashMap<>();
    private final StationRuntimeStore store;

    public StationRuntimeRegistry(StationRuntimeStore store) {
        this.store = store;
    }

    public void loadAll() {
        runtimes.clear();
        byInventory.clear();
        add(store.loadAll());
    }

    /** Las de un mundo que se carga más tarde: abrir una creaba otra vacía y al guardar se perdía lo que había. */
    public void loadWorld(String world) {
        add(store.loadWorld(world));
    }

    private void add(List<StationRuntime> loaded) {
        for (StationRuntime runtime : loaded) {
            if (runtimes.putIfAbsent(runtime.key(), runtime) == null) {
                byInventory.put(runtime.inventory(), runtime);
            }
        }
    }

    public Optional<StationRuntime> findByInventory(Inventory inventory) {
        return Optional.ofNullable(byInventory.get(inventory));
    }

    public void saveAll() {
        for (StationRuntime runtime : runtimes.values()) {
            store.save(runtime);
        }
    }

    public StationRuntime getOrCreate(String stationDefId, String world, int x, int y, int z, int inventorySize,
            String guiTitle) {

        String key = StationRuntime.keyOf(world, x, y, z);
        StationRuntime runtime = runtimes.computeIfAbsent(key,
                k -> new StationRuntime(stationDefId, world, x, y, z, inventorySize, guiTitle));
        byInventory.putIfAbsent(runtime.inventory(), runtime);
        return runtime;
    }

    /**
     * La ventana que se le abre a {@code player}: con el tamaño y el título que la estación tiene ahora (antes, los
     * del primer día) y dibujada si la ven todos los que miran, porque es la misma para todos.
     */
    public Inventory window(Player player, StationRuntime runtime, CustomStation station) {
        List<HumanEntity> viewers = List.copyOf(runtime.inventory().getViewers());
        int size = StationRuntimeStore.sizeFor(station.inventorySize(), lastUsedSlot(runtime.inventory()));
        boolean drawn = StationMenus.sees(player, size) && viewers.stream()
                .allMatch(viewer -> viewer instanceof Player other && StationMenus.sees(other, size));
        Component title = StationMenus.title(station, size, drawn);
        if (!runtime.looks(size, title)) {
            byInventory.remove(runtime.inventory());
            runtime.rebuild(size, title);
            byInventory.put(runtime.inventory(), runtime);
            viewers.forEach(viewer -> viewer.openInventory(runtime.inventory()));
        }
        return runtime.inventory();
    }

    private static int lastUsedSlot(Inventory inventory) {
        int last = inventory.getSize() - 1;
        while (last >= 0 && inventory.getItem(last) == null) {
            last--;
        }
        return last;
    }

    public Optional<StationRuntime> get(String world, int x, int y, int z) {
        return Optional.ofNullable(runtimes.get(StationRuntime.keyOf(world, x, y, z)));
    }

    public void remove(String world, int x, int y, int z) {
        StationRuntime removed = runtimes.remove(StationRuntime.keyOf(world, x, y, z));
        if (removed != null) {
            byInventory.remove(removed.inventory());
        }
        store.delete(world, x, y, z);
    }

    public Collection<StationRuntime> getAll() {
        return runtimes.values();
    }

}
