package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** El bloque de delante: lo que no está en {@code blocks} es aire. */
class FakeFront extends FakeWorld implements FrontWorld {
    final Map<BlockPos, String> blocks = new HashMap<>();
    final Set<String> special = new HashSet<>();
    final Set<String> unfit = new HashSet<>(Set.of("CHEST", "PLAYER_HEAD", "OAK_DOOR", "IRON_INGOT"));
    final List<ItemStack> spilled = new ArrayList<>();
    List<ItemStack> drops = List.of();
    List<ItemStack> extra = List.of();
    boolean natural = true;
    boolean cancelled;
    int events;

    @Override public Kind kind(BlockPos p, String tool) {
        String m = blocks.get(p);
        return m == null ? Kind.EMPTY : special.contains(m) ? Kind.SPECIAL : Kind.BLOCK;
    }

    @Override public String material(BlockPos p) { return blocks.getOrDefault(p, "AIR"); }

    @Override public List<ItemStack> drops(UUID owner, BlockPos p, String tool) { return drops; }

    @Override public Broken breakBlock(UUID owner, BlockPos p, String tool) {
        events++;
        if (cancelled) return null;
        blocks.remove(p);
        return new Broken(natural, extra);
    }

    @Override public void spill(BlockPos p, List<ItemStack> left) { spilled.addAll(left); }

    @Override public boolean placeable(String material) { return !unfit.contains(material); }

    @Override public boolean fits(BlockPos p, String material) { return !blocks.containsKey(p) && !special.contains(material); }

    @Override public boolean place(UUID owner, BlockPos p, BlockPos against, ItemStack item) {
        events++;
        if (cancelled) return false;
        blocks.put(p, item.getType().name());
        return true;
    }

    boolean covered;
    int honey;
    boolean fertile = true;
    final Set<BlockPos> water = new HashSet<>();

    @Override public boolean airAbove(BlockPos p) { return !covered; }

    @Override public int honey(BlockPos p) { return honey; }

    @Override public boolean change(UUID owner, BlockPos p, String to) {
        events++;
        if (cancelled) return false;
        blocks.put(p, to);
        return true;
    }

    @Override public boolean emptyHive(UUID owner, BlockPos p) {
        events++;
        if (cancelled) return false;
        honey = 0;
        return true;
    }

    @Override public boolean boneMeal(BlockPos p) {
        events++;
        return fertile;
    }

    @Override public boolean water(BlockPos p) {
        if (!loaded(p)) throw new AssertionError("se leyó un chunk sin cargar");
        return water.contains(p);
    }
}
