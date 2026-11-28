package com.sack.rpgroll.utilities.device;

import java.util.Optional;
import java.util.Set;

/** Decide si se puede colocar un dispositivo; devuelve la clave de idioma del rechazo. -1 = ilimitado. */
public final class PlacementRules {
    public record PlaceContext(String world, boolean hasPlacePerm, boolean hasTypePerm, boolean hasTierPerm,
            boolean bypass, int ownerCount, int chunkCount) {
    }

    private final int perPlayer;
    private final int perChunk;
    private final Set<String> disabledWorlds;

    public PlacementRules(int perPlayer, int perChunk, Set<String> disabledWorlds) {
        this.perPlayer = perPlayer;
        this.perChunk = perChunk;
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
            if (perPlayer >= 0 && c.ownerCount() >= perPlayer) {
                return Optional.of("place.denied.limit-player");
            }
            if (perChunk >= 0 && c.chunkCount() >= perChunk) {
                return Optional.of("place.denied.limit-chunk");
            }
        }
        return Optional.empty();
    }
}
