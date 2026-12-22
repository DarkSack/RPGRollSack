package com.sack.rpgroll.traders.fakes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Un mundo de bloques con lo que guarda cada chunk en memoria. */
public final class FakeChunks {

    public final World world = mock(World.class);
    /** "x,z" de chunk → su lista guardada. */
    public final Map<String, List<String>> stored = new HashMap<>();
    public final Set<String> unloaded = new HashSet<>();
    private final Map<String, Block> blocks = new HashMap<>();
    private final Map<String, Chunk> chunks = new HashMap<>();

    public FakeChunks() {
        when(world.getName()).thenReturn("world");
        when(world.isChunkLoaded(anyInt(), anyInt())).thenAnswer(i -> !unloaded.contains(i.getArgument(0) + "," + i.getArgument(1)));
        when(world.getChunkAt(anyInt(), anyInt())).thenAnswer(i -> chunk(i.getArgument(0), i.getArgument(1)));
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(i ->
                block(i.getArgument(0), i.getArgument(1), i.getArgument(2), Material.AIR));
    }

    /** El de ahí; si aún no existe, lo crea de {@code type}. */
    public Block block(int x, int y, int z, Material type) {
        Block known = blocks.get(x + "," + y + "," + z);
        if (known != null) {
            return known;
        }
        Block b = mock(Block.class);
        blocks.put(x + "," + y + "," + z, b);
        Chunk chunk = chunk(x >> 4, z >> 4);
        when(b.getX()).thenReturn(x);
        when(b.getY()).thenReturn(y);
        when(b.getZ()).thenReturn(z);
        when(b.getWorld()).thenReturn(world);
        when(b.getChunk()).thenReturn(chunk);
        when(b.getType()).thenReturn(type);
        when(b.isPassable()).thenAnswer(i -> b.getType() == Material.AIR);
        when(b.getLocation()).thenAnswer(i -> new Location(world, x, y, z));
        return b;
    }

    private Chunk chunk(int x, int z) {
        String at = x + "," + z;
        Chunk known = chunks.get(at);
        if (known != null) {
            return known;
        }
        Chunk c = mock(Chunk.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(c.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(any(), any())).thenAnswer(i -> stored.get(at));
        doAnswer(i -> stored.put(at, i.getArgument(2))).when(pdc).set(any(), any(), any());
        doAnswer(i -> stored.remove(at)).when(pdc).remove(any());
        chunks.put(at, c);
        return c;
    }
}
