package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Cajones y jugadores sin servidor. */
class StoreFixture {
    final FakeStacks stacks = new FakeStacks();
    final List<Device> touched = new ArrayList<>();
    final ItemStack[] mine = new ItemStack[36];
    final Player player = player("Sack");

    DrawerType type(String yaml) { return type(yaml, new Compacting(java.util.List::of, stacks)); }

    DrawerType type(String yaml, Compacting compacting) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(e);
        }
        BlockFile.Result r = BlockFile.parse("cajon", y, tier -> 1000);
        if (r.def() == null) throw new AssertionError(r.reason());
        return new DrawerType(r.def(), () -> BlockLook.of("cajon"), stacks, compacting, touched::add);
    }

    DrawerType single() { return type("{type: drawer, tier: 1, bins: 1, capacity: 2048}"); }

    Device drawer(DrawerType t) {
        return new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, stacks));
    }

    ItemStack of(String kind, int n) { return stacks.of(kind, n); }

    /** La mano es la casilla 0, como con la barra en la primera. */
    Player player(String name) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> mine.clone());
        when(inv.getItemInMainHand()).thenAnswer(i -> mine[0] == null ? stacks.air() : mine[0]);
        doAnswer(i -> mine[0] = i.getArgument(0)).when(inv).setItemInMainHand(any());
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(UUID.nameUUIDFromBytes(name.getBytes()));
        when(p.isConnected()).thenReturn(true);
        return p;
    }

    int has(String kind) {
        int n = 0;
        for (ItemStack s : mine) if (!stacks.empty(s) && stacks.kind(s).equals(kind)) n += s.getAmount();
        return n;
    }
}
