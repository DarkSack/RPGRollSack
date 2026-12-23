package com.sack.rpgroll.mobs.encounter;

import java.util.Optional;
import java.util.Set;

/** Por qué no se abre un altar. */
public final class AltarCheck {

    /** En el orden en que se dicen. */
    public enum Reason {
        COOLDOWN, BIOME, HEIGHT, TIME, REGION, PROTECTED, NO_ROOM, TOO_CLOSE, TOO_MANY
    }

    /**
     * @param openShare    parte de la arena con sitio libre, de 0 a 1
     * @param nearestFight bloques hasta la pelea más cercana de ese mundo
     * @param cooldownLeft milisegundos que le quedan de espera al jugador
     */
    public record Site(String biome, int y, boolean day, Set<String> regions, double openShare, double nearestFight,
            int fights, boolean protectedLand, long cooldownLeft) {
    }

    private AltarCheck() {
    }

    public static Optional<Reason> reason(EncounterDefinition altar, Site site, int maxActive) {

        if (site.cooldownLeft() > 0) {
            return Optional.of(Reason.COOLDOWN);
        }
        if (!altar.biomes().isEmpty() && !altar.biomes().contains(site.biome())) {
            return Optional.of(Reason.BIOME);
        }
        if (altar.minY() != null && site.y() < altar.minY() || altar.maxY() != null && site.y() > altar.maxY()) {
            return Optional.of(Reason.HEIGHT);
        }
        if (altar.time() != EncounterDefinition.Time.ANY
                && site.day() != (altar.time() == EncounterDefinition.Time.DAY)) {
            return Optional.of(Reason.TIME);
        }
        if (!altar.regions().isEmpty() && altar.regions().stream().noneMatch(site.regions()::contains)) {
            return Optional.of(Reason.REGION);
        }
        if (site.protectedLand() && !altar.allowProtected()) {
            return Optional.of(Reason.PROTECTED);
        }
        if (site.openShare() < 0.5) {
            return Optional.of(Reason.NO_ROOM);
        }
        if (site.nearestFight() < altar.radius() * 2) {
            return Optional.of(Reason.TOO_CLOSE);
        }
        return site.fights() >= maxActive ? Optional.of(Reason.TOO_MANY) : Optional.empty();
    }

}
