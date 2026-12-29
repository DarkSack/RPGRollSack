package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.LimitGroup;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Decide si se puede colocar un dispositivo; devuelve la clave de idioma del rechazo. -1 = ilimitado. */
public final class PlacementRules {
    public record PlaceContext(String world, boolean hasPlacePerm, boolean hasTypePerm, boolean hasTierPerm,
            boolean bypass, int ownerCount, int chunkCount, LimitGroup group) {
    }

    public record Limit(int perPlayer, int perChunk) {}

    private final Map<LimitGroup, Limit> limits;
    private final Set<String> disabledWorlds;

    public PlacementRules(Limit machines, Limit cables, Limit transport, Limit storage, Set<String> disabledWorlds) {
        this.limits = Map.of(LimitGroup.MACHINE, machines, LimitGroup.CABLE, cables, LimitGroup.TRANSPORT, transport,
                LimitGroup.STORAGE, storage);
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
            int player = limits.get(c.group()).perPlayer();
            int chunk = limits.get(c.group()).perChunk();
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
