package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.common.block.ItemContainerEvent.Change;
import com.sack.rpgroll.common.block.ItemContainers;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * Las piezas de almacén por la puerta común de la Lib, para extractores, indexadores y otros plugins. Sin marca propia: lo que
 * guardan va a nuestra base, con lo del otro lado. Solo se carga con la Lib 1.1.19 o posterior.
 */
public final class StoreContainers implements ItemContainers, Listener {
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> mayUse;
    private final Consumer<ItemContainerEvent> events;
    private final Set<Device> here = Collections.newSetFromMap(new IdentityHashMap<>());

    public StoreContainers(ChunkIndex index, BiPredicate<Player, Device> mayUse, Consumer<ItemContainerEvent> events) {
        this.index = index;
        this.mayUse = mayUse;
        this.events = events;
    }

    /** Aquí y no en el plugin: si él nombrara {@link ItemContainers}, no cargaría con una Lib anterior. */
    public void register(Plugin plugin) {
        ItemContainers.register(plugin, this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override public Optional<ItemContainer> at(Block cell) {
        return index.at(BlockPos.of(cell)).filter(d -> d.type instanceof StoreType && ItemPusher.ready(d)).map(Box::new);
    }

    public void arrived(Device d) {
        if (d.type instanceof StoreType && here.add(d)) events.accept(new ItemContainerEvent(new Box(d), Change.APPEARED));
    }

    /** Se rompe, lo para un admin o se descargó sin avisar antes. */
    public void left(Device d) {
        gone(d, d.busy ? Change.REMOVED : Change.UNLOADED);
    }

    /** Antes de que sus dispositivos salgan del índice: quien escucha aún puede leerlos. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnload(ChunkUnloadEvent e) {
        ChunkKey k = new ChunkKey(e.getWorld().getName(), e.getChunk().getX(), e.getChunk().getZ());
        List.copyOf(index.in(k)).forEach(d -> gone(d, Change.UNLOADED));
    }

    private void gone(Device d, Change change) {
        if (here.remove(d)) events.accept(new ItemContainerEvent(new Box(d), change));
    }

    private final class Box implements ItemContainer {
        private final Device d;
        private final StoreType type;

        Box(Device d) {
            this.d = d;
            this.type = (StoreType) d.type;
        }

        @Override public Block anchor() { return Bukkit.getWorld(d.pos.world()).getBlockAt(d.pos.x(), d.pos.y(), d.pos.z()); }
        @Override public List<Block> cells() { return List.of(anchor()); }
        @Override public int slots() { return type.slots(d); }
        @Override public ItemStack item(int slot) { return type.item(d, slot); }
        @Override public long amount(int slot) { return type.amount(d, slot); }
        /** Por el controlador se llega a todos sus cajones: hace falta permiso en cada uno. */
        @Override public boolean may(Player p) { return mayUse.test(p, d) && (!(type instanceof ControllerType c) || c.pieces(d).stream().allMatch(x -> mayUse.test(p, x))); }
        @Override public int insert(ItemStack s, boolean simulate) { return ItemPusher.ready(d) ? type.insert(d, s, simulate) : 0; }
        @Override public int take(int slot, int amount) { return ItemPusher.ready(d) ? type.take(d, slot, amount) : 0; }
    }
}
