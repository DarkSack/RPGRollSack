package com.sack.rpgroll.utilities.device;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Dispositivos cargados, por posición, id y chunk. Solo el hilo principal. */
public final class ChunkIndex {
    private final Map<UUID, Device> byId = new HashMap<>();
    private final Map<BlockPos, Device> byPos = new HashMap<>();
    private final Map<ChunkKey, Map<UUID, Device>> byChunk = new HashMap<>();

    public void put(Device d) {
        remove(d.id);
        byId.put(d.id, d);
        byPos.put(d.pos, d);
        byChunk.computeIfAbsent(d.pos.chunk(), k -> new HashMap<>()).put(d.id, d);
    }

    public void remove(UUID id) {
        Device d = byId.remove(id);
        if (d == null) {
            return;
        }
        byPos.remove(d.pos);
        ChunkKey k = d.pos.chunk();
        Map<UUID, Device> m = byChunk.get(k);
        m.remove(id);
        if (m.isEmpty()) {
            byChunk.remove(k);
        }
    }

    public Optional<Device> at(BlockPos p) { return Optional.ofNullable(byPos.get(p)); }
    public Optional<Device> byId(UUID id) { return Optional.ofNullable(byId.get(id)); }
    public Collection<Device> in(ChunkKey k) { return List.copyOf(byChunk.getOrDefault(k, Map.of()).values()); }
    public Collection<Device> all() { return List.copyOf(byId.values()); }
    /** Los cables ({@code plainDrop}) llevan su propio límite: se cuentan aparte del resto. */
    public int countIn(ChunkKey k, boolean plainDrop) {
        return (int) byChunk.getOrDefault(k, Map.of()).values().stream()
                .filter(d -> d.type.plainDrop() == plainDrop).count();
    }

    // shortcut: recorre todo; subir a un contador por dueño si hay miles de dispositivos.
    public int countByOwner(UUID owner, boolean plainDrop) {
        return (int) byId.values().stream().filter(d -> d.owner.equals(owner) && d.type.plainDrop() == plainDrop)
                .count();
    }
}
