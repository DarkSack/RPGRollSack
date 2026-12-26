package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Lo que toda máquina de mundo pregunta, sin servidor. */
public class FakeWorld implements WorldAccess {
    public long now;
    public boolean online = true;
    public boolean powered;
    public int asked;
    public final Set<BlockPos> unloaded = new HashSet<>();
    public final Set<BlockPos> locked = new HashSet<>();

    @Override public long now() { return now; }
    @Override public boolean loaded(BlockPos p) { return !unloaded.contains(p); }
    @Override public boolean online(UUID owner) { return online; }
    @Override public boolean powered(BlockPos p) { return powered; }

    /** Lo que responde el plugin de un contenedor propio. */
    public final java.util.Map<BlockPos, Boolean> uses = new java.util.HashMap<>();

    @Override public boolean mayUse(UUID owner, BlockPos p) {
        return uses.containsKey(p) ? online && uses.get(p) : mayBreak(owner, p);
    }

    @Override public boolean mayBreak(UUID owner, BlockPos p) {
        asked++;
        return online && !locked.contains(p);
    }

    @Override public boolean mayPlace(UUID owner, BlockPos p, ItemStack item) {
        return mayBreak(owner, p);
    }
}
