package com.sack.rpgroll.traders.block;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Qué objeto propio se puso en cada bloque. Lo guarda cada chunk en sus datos ({@code rpgroll-traders:blocks}), como
 * {@code id@x,y,z:MATERIAL}. Solo en el hilo principal.
 */
public final class PlacedBlocks {

    private static final NamespacedKey KEY = new NamespacedKey("rpgroll-traders", "blocks");
    private static final Pattern ENTRY = Pattern.compile("(.+)@(-?\\d{1,9}),(-?\\d{1,9}),(-?\\d{1,9}):(\\w+)");

    private static List<String> stored(Chunk chunk) {
        List<String> list = chunk.getPersistentDataContainer().get(KEY, PersistentDataType.LIST.strings());
        return list == null ? List.of() : list;
    }

    private static void store(Chunk chunk, List<String> entries) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        if (entries.isEmpty()) {
            pdc.remove(KEY);
        } else {
            pdc.set(KEY, PersistentDataType.LIST.strings(), entries);
        }
    }

    private static String place(Block b) {
        return "@" + b.getX() + "," + b.getY() + "," + b.getZ() + ":";
    }

    public void put(Block b, String item) {
        remove(b);
        List<String> entries = new ArrayList<>(stored(b.getChunk()));
        entries.add(item + place(b) + b.getType().name());
        store(b.getChunk(), entries);
    }

    /** @return el objeto que había */
    public Optional<String> remove(Block b) {
        List<String> entries = stored(b.getChunk());
        String place = place(b);
        Optional<String> was = entries.stream().filter(e -> e.contains(place)).findFirst();
        was.ifPresent(entry -> store(b.getChunk(), entries.stream().filter(e -> !e.contains(place)).toList()));
        return was.map(e -> e.substring(0, e.indexOf(place)));
    }

    /** Si ahí hay ahora otro material, ya no es él, y se olvida. */
    public Optional<String> at(Block b) {
        String place = place(b);
        Optional<String> entry = stored(b.getChunk()).stream().filter(e -> e.contains(place)).findFirst();
        if (entry.isPresent() && !entry.get().endsWith(":" + b.getType().name())) {
            remove(b);
            return Optional.empty();
        }
        return entry.map(e -> e.substring(0, e.indexOf(place)));
    }

    /** ¿Hay alguno a {@code radius} bloques que cumpla {@code test}? Solo mira los chunks cargados. */
    public boolean any(Location at, int radius, BiPredicate<String, Block> test) {
        World world = at.getWorld();
        for (int cx = at.getBlockX() - radius >> 4; cx <= at.getBlockX() + radius >> 4; cx++) {
            for (int cz = at.getBlockZ() - radius >> 4; cz <= at.getBlockZ() + radius >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    continue;
                }
                for (String entry : stored(world.getChunkAt(cx, cz))) {
                    Matcher m = ENTRY.matcher(entry);
                    if (!m.matches()) {
                        continue;
                    }
                    int x = Integer.parseInt(m.group(2));
                    int y = Integer.parseInt(m.group(3));
                    int z = Integer.parseInt(m.group(4));
                    double dx = x + 0.5 - at.getX();
                    double dy = y + 0.5 - at.getY();
                    double dz = z + 0.5 - at.getZ();
                    if (dx * dx + dy * dy + dz * dz > (double) radius * radius) {
                        continue;
                    }
                    Block b = world.getBlockAt(x, y, z);
                    if (b.getType().name().equals(m.group(5)) && test.test(m.group(1), b)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
