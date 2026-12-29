package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Unidades y discos sin servidor. Un disco es aquí PAPER#tipo, y con número, PAPER#tipo/número/llave. */
public final class DiskFixture {
    public final FakeStacks stacks;
    public final List<Device> touched = new ArrayList<>();
    public final List<Device> seen = new ArrayList<>();
    public final DiskItems items = mock(DiskItems.class);
    public final Map<String, Long> bytes = new HashMap<>(Map.of("disk_64", 64L, "disk_1k", 1_024L, "disk_16k", 16_384L));
    public final DiskStore store;
    public final DriveType type;

    /** Con una base que nunca tiene nada. */
    public DiskFixture(FakeStacks stacks, Consumer<Device> touched) { this(stacks, empty(), Runnable::run, touched); }

    public DiskFixture(FakeStacks stacks, DiskRepository repo, Executor main, Consumer<Device> also) {
        this.stacks = stacks;
        this.store = new DiskStore(repo, stacks, stacks::kind, t -> bytes.getOrDefault(t, 0L), main, () -> 5_000L);
        when(items.type(any())).thenAnswer(i -> parts(i.getArgument(0)).map(p -> p[0]).filter(bytes::containsKey));
        when(items.ticket(any())).thenAnswer(i -> parts(i.getArgument(0)).filter(p -> p.length == 3).map(p -> new Ticket(UUID.fromString(p[1]), p[2])));
        when(items.blank(any())).thenAnswer(i -> disk(i.getArgument(0)));
        when(items.with(any(), any(), any())).thenAnswer(i -> disk(i.getArgument(0), i.getArgument(1)));
        when(items.fits(any())).thenAnswer(i -> !stacks.carries(i.getArgument(0)));
        when(items.lore(any())).thenReturn(List.of());
        RecipeItems recipes = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false, m -> stacks.of(m.name(), 1), stacks);
        this.type = new DriveType(TestBlocks.def("disk_drive", "{type: drive, tier: 2}"), EnergyConfig.DEFAULTS, () -> BlockLook.of("disk_drive"),
                stacks, store, items, () -> recipes, d -> {
            touched.add(d);
            also.accept(d);
        }, seen::add);
    }

    private static DiskRepository empty() {
        DiskRepository r = mock(DiskRepository.class);
        when(r.byId(any())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(r.inside(any())).thenReturn(CompletableFuture.completedFuture(List.of()));
        when(r.lostDrive(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(r.lost(any(), any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        return r;
    }

    private Optional<String[]> parts(ItemStack s) {
        String k = stacks.empty(s) ? null : stacks.kind(s);
        return k == null || !k.startsWith("PAPER#disk_") ? Optional.empty() : Optional.of(k.substring(6).split("/"));
    }

    public ItemStack disk(String type) { return stacks.of("PAPER#" + type, 1); }
    public ItemStack disk(String type, Ticket t) { return stacks.of("PAPER#" + type + "/" + t.id() + "/" + t.key(), 1); }

    /** Una nueva, con esos discos sin número, energía de sobra y ya encendida. */
    public Device drive(BlockPos at, UUID owner, String... disks) {
        Device d = new Device(UUID.randomUUID(), type, at, owner, "TRUSTED", DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        for (int i = 0; i < disks.length; i++) if (disks[i] != null) d.inventory.set(i, disk(disks[i]));
        charge(d);
        type.arrived(d);
        type.tick(d, 1);
        return d;
    }

    public void charge(Device d) { EnergySpec.setStored(d, type.energy().capacity()); }

    /** Todo lo que se ve en ella, sumado. */
    public Map<String, Long> all(Device d) {
        Map<String, Long> out = new HashMap<>();
        for (int i = 0; i < type.slots(d); i++) if (type.amount(d, i) > 0) out.merge(stacks.kind(type.item(d, i)), type.amount(d, i), Long::sum);
        return out;
    }
}
