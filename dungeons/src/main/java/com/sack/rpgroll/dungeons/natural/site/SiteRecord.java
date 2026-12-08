package com.sack.rpgroll.dungeons.natural.site;

import java.util.HashSet;
import java.util.Set;

/** Lo que se recuerda de una ruina. Mutable: solo se toca en el hilo principal. */
public final class SiteRecord {

    private final String naturalId;
    private boolean cleared;
    private long clearedAt;
    private final Set<Long> containers = new HashSet<>();
    private final Set<Long> scannedChunks = new HashSet<>();

    public SiteRecord(String naturalId) {
        this.naturalId = naturalId;
    }

    public String naturalId() {
        return naturalId;
    }

    public boolean cleared() {
        return cleared;
    }

    public long clearedAt() {
        return clearedAt;
    }

    public void markCleared(long now) {
        cleared = true;
        clearedAt = now;
    }

    /** Vuelve a armarse: deja de contar como despejada. */
    public void rearm() {
        cleared = false;
    }

    /** Contenedores de la ruina, empaquetados con {@link #pack}. */
    public Set<Long> containers() {
        return containers;
    }

    /** Chunks ya revisados en busca de contenedores ({@code Chunk.getChunkKey}). */
    public Set<Long> scannedChunks() {
        return scannedChunks;
    }

    /** Como el {@code BlockPos.asLong} de Minecraft: x 26 bits, z 26 bits, y 12 bits. */
    public static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | (long) y & 0xFFFL;
    }

    public static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    public static int unpackY(long packed) {
        return (int) (packed << 52 >> 52);
    }

    public static int unpackZ(long packed) {
        return (int) (packed << 26 >> 38);
    }

    void restore(boolean cleared, long clearedAt) {
        this.cleared = cleared;
        this.clearedAt = clearedAt;
    }
}
