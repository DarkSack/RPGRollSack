package com.sack.rpgroll.utilities.device;

import java.util.Optional;
import java.util.Set;

/** Decide si se puede colocar un dispositivo; devuelve la clave de idioma del rechazo. -1 = ilimitado. */
public final class PlacementRules {
    public record PlaceContext(String world, boolean hasPlacePerm, boolean hasTypePerm, boolean hasTierPerm,
            boolean bypass, int ownerCount, int chunkCount, boolean cable) {
    }

    private final int perPlayer;
    private final int perChunk;
    private final int cablesPerPlayer;
    private final int cablesPerChunk;
    private final Set<String> disabledWorlds;

    /** Los cables ({@code PlaceContext.cable}) tienen sus propios límites: una red necesita muchos. */
    public PlacementRules(int perPlayer, int perChunk, int cablesPerPlayer, int cablesPerChunk,
            Set<String> disabledWorlds) {
        this.perPlayer = perPlayer;
        this.perChunk = perChunk;
        this.cablesPerPlayer = cablesPerPlayer;
        this.cablesPerChunk = cablesPerChunk;
        this.disabledWorlds = disabledWorlds;
    }

    /** {@code bypass} se salta los límites, no el mundo ni los permisos. */
    public Optional<String> deny(PlaceContext c) {
        if (disabledWorlds.contains(c.world())) {
            return Optional.of("place.denied.world");
        }
        if (!c.hasPlacePerm() || !c.hasTypePerm()) {
            return Optional.of("place.denied.permission");
        }
        if (!c.hasTierPerm()) {
            return Optional.of("place.denied.tier");
        }
        if (!c.bypass()) {
            int player = c.cable() ? cablesPerPlayer : perPlayer;
            int chunk = c.cable() ? cablesPerChunk : perChunk;
            if (player >= 0 && c.ownerCount() >= player) {
                return Optional.of("place.denied.limit-player");
            }
            if (chunk >= 0 && c.chunkCount() >= chunk) {
                return Optional.of("place.denied.limit-chunk");
            }
        }
        return Optional.empty();
    }
}
