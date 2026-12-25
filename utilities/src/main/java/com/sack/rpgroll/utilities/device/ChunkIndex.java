package com.sack.rpgroll.utilities.device;

import java.util.ArrayList;
import java.util.Set;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Dispositivos cargados, por posición, id y chunk. Solo el hilo principal. */
public final class ChunkIndex {
    private final Map<UUID, Device> byId = new HashMap<>();
    private final Map<BlockPos, Device> byPos = new HashMap<>();
    private final Map<ChunkKey, Map<UUID, Device>> byChunk = new HashMap<>();

    /** Una máquina montada: sus piezas y, por cara, las posiciones de fuera que la tocan. */
    private record Claim(Set<BlockPos> pieces, List<List<BlockPos>> outside) {}

    private final Map<UUID, Claim> claims = new HashMap<>();
    private final Map<BlockPos, Device> wholes = new HashMap<>();

    /** Esas piezas son ahora {@code controller}; sustituye a lo que tuviera. {@code outside}, en el orden de las caras. */
    public void claim(Device controller, Set<BlockPos> pieces, List<List<BlockPos>> outside) {
        release(controller);
        claims.put(controller.id, new Claim(Set.copyOf(pieces), List.copyOf(outside)));
        pieces.forEach(p -> wholes.put(p, controller));
    }

    public void release(Device controller) {
        Claim c = claims.remove(controller.id);
        if (c != null) c.pieces().forEach(wholes::remove);
    }

    /** El dispositivo con el que se trata en esa posición: el controlador si es una pieza montada; si no, {@link #at}. */
    public Optional<Device> whole(BlockPos p) {
        Device d = wholes.get(p);
        return d != null ? Optional.of(d) : at(p);
    }

    /** Las posiciones que tocan esa cara: las del conjunto si está montada; si no, la vecina de siempre. */
    public List<BlockPos> outside(Device d, int face) {
        Claim c = claims.get(d.id);
        return c == null ? List.of(d.pos.neighbours().get(face)) : c.outside().get(face);
    }

    /** Dónde está: su posición y, montada, las de sus piezas. */
    public Set<BlockPos> body(Device d) {
        Claim c = claims.get(d.id);
        if (c == null) return Set.of(d.pos);
        Set<BlockPos> out = new HashSet<>(c.pieces());
        out.add(d.pos);
        return out;
    }

    /** Los dispositivos que tocan esa cara, uno por conjunto y sin ella misma. */
    public List<Device> around(Device d, int face) {
        List<Device> out = new ArrayList<>(1);
        for (BlockPos p : outside(d, face)) {
            Device n = whole(p).orElse(null);
            if (n != null && n != d && !out.contains(n)) out.add(n);
        }
        return out;
    }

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
        release(d);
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
