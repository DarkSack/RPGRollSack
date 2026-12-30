package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.CookingItems;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Las estaciones de los chunks cargados. Cada una se guarda en el PDC de su chunk, con una clave por posición, y viaja con él:
 * copiar o borrar el mundo se lleva también sus estaciones.
 */
public final class StationRepository {

    private static final String PREFIX = "station/";
    private static final Pattern POSITION = Pattern.compile(PREFIX + "(-?\\d{1,9})_(-?\\d{1,9})_(-?\\d{1,9})");

    private final StationCodec<ItemStack> codec;
    private final Map<Block, Station> loaded = new HashMap<>();
    private final Set<Place> chunks = new HashSet<>();

    private record Place(World world, int x, int z) {
    }

    public StationRepository(StationCodec<ItemStack> codec) {
        this.codec = codec;
    }

    public Optional<Station> get(Block block) {
        return Optional.ofNullable(loaded.get(block));
    }

    public Collection<Station> loaded() {
        return List.copyOf(loaded.values());
    }

    /** Si ya se leyeron las estaciones de ese chunk: si no, que no haya ninguna no dice nada. */
    boolean knows(World world, int blockX, int blockZ) {
        return chunks.contains(new Place(world, blockX >> 4, blockZ >> 4));
    }

    void put(Station station) {
        chunks.add(place(station.block()));
        loaded.put(station.block(), station);
        save(station);
    }

    /** Una bloqueada no se reescribe: sus bytes son de una versión que los entiende. */
    void save(Station station) {
        if (!station.locked()) {
            pdc(station.block().getChunk()).set(key(station.block()), PersistentDataType.BYTE_ARRAY,
                    codec.write(station.state(), station.facing()));
        }
    }

    void remove(Station station) {
        loaded.remove(station.block());
        pdc(station.block().getChunk()).remove(key(station.block()));
    }

    List<Station> load(Chunk chunk) {
        List<Station> out = new ArrayList<>();
        chunks.add(new Place(chunk.getWorld(), chunk.getX(), chunk.getZ()));
        PersistentDataContainer pdc = pdc(chunk);
        for (NamespacedKey key : pdc.getKeys()) {
            if (!key.getNamespace().equals(CookingItems.NAMESPACE)) {
                continue;
            }
            Matcher at = POSITION.matcher(key.getKey());
            if (!at.matches()) {
                continue; // no la escribió este plugin
            }
            Block block = chunk.getWorld().getBlockAt(Integer.parseInt(at.group(1)), Integer.parseInt(at.group(2)),
                    Integer.parseInt(at.group(3)));
            StationCodec.Saved<ItemStack> saved = codec.read(pdc.get(key, PersistentDataType.BYTE_ARRAY));
            Station station = new Station(block, saved.state(), saved.facing());
            loaded.put(block, station);
            out.add(station);
        }
        return out;
    }

    /** Además de cada cambio, al descargar se apunta por dónde iba la tanda en marcha. */
    List<Station> unload(Chunk chunk) {
        List<Station> out = loaded.values().stream().filter(s -> s.block().getChunk().equals(chunk)).toList();
        out.forEach(station -> {
            save(station);
            loaded.remove(station.block());
        });
        chunks.remove(new Place(chunk.getWorld(), chunk.getX(), chunk.getZ()));
        return out;
    }

    /** Se descargó entero: sus chunks sin estaciones no avisan, y apuntados lo dejarían en memoria. */
    void forget(World world) {
        chunks.removeIf(place -> place.world().equals(world));
    }

    private static Place place(Block block) {
        return new Place(block.getWorld(), block.getX() >> 4, block.getZ() >> 4);
    }

    private static PersistentDataContainer pdc(Chunk chunk) {
        return chunk.getPersistentDataContainer();
    }

    private static NamespacedKey key(Block b) {
        return new NamespacedKey(CookingItems.NAMESPACE, PREFIX + b.getX() + "_" + b.getY() + "_" + b.getZ());
    }
}
