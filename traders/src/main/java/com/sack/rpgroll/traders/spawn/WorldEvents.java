package com.sack.rpgroll.traders.spawn;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Los eventos en marcha en cada mundo. Solo en memoria: un reinicio los olvida, como hace RPGRoll-Seasons. */
final class WorldEvents {

    private final Clock clock;
    /** Mundo → evento → cuándo acaba. */
    private final Map<String, Map<String, Long>> until = new HashMap<>();

    WorldEvents(Clock clock) {
        this.clock = clock;
    }

    /** Si ya está en marcha, lo alarga; nunca lo acorta. */
    void start(String world, String event, Duration d) {
        until.computeIfAbsent(world, w -> new HashMap<>()).merge(event, clock.millis() + d.toMillis(), Math::max);
    }

    /** @return ¿estaba en marcha? */
    boolean stop(String world, String event) {
        return active(world).contains(event) && until.get(world).remove(event) != null;
    }

    Set<String> active(String world) {
        Map<String, Long> here = until.get(world);
        if (here == null) {
            return Set.of();
        }
        here.values().removeIf(end -> end <= clock.millis());
        return here.keySet().stream().collect(Collectors.toUnmodifiableSet());
    }
}
