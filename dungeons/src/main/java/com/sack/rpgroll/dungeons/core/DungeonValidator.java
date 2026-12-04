package com.sack.rpgroll.dungeons.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Busca en una definición lo que la haría fallar al jugarla. Lo que consulta al servidor (mobs, mundos,
 * ítems, acciones) se inyecta, así que se prueba sin servidor.
 */
public final class DungeonValidator {

    /**
     * @param blocking la mazmorra no se puede jugar: no se deja entrar
     * @param key      clave de idioma bajo {@code validate.}
     * @param args     pares nombre, valor para esa clave
     */
    public record Problem(boolean blocking, String key, Object... args) {
    }

    private final Predicate<String> mobExists;
    private final Predicate<String> worldExists;
    private final Predicate<String> itemExists;
    private final Predicate<String> actionExists;

    public DungeonValidator(Predicate<String> mobExists, Predicate<String> worldExists, Predicate<String> itemExists,
            Predicate<String> actionExists) {
        this.mobExists = mobExists;
        this.worldExists = worldExists;
        this.itemExists = itemExists;
        this.actionExists = actionExists;
    }

    /** Solo lo que impide jugarla: es lo que se mira cada vez que un grupo quiere entrar. */
    public boolean playable(DungeonDefinition definition) {

        List<Problem> problems = new ArrayList<>();
        validateRooms(definition, problems);
        return problems.stream().noneMatch(Problem::blocking);
    }

    public List<Problem> validate(DungeonDefinition definition) {

        List<Problem> problems = new ArrayList<>();
        validateRooms(definition, problems);

        if (definition.loot().isEmpty()) {
            problems.add(new Problem(false, "no-loot"));
        }

        for (DungeonLootEntry entry : definition.loot()) {
            if (entry.type() == LootType.ITEM && (entry.reference() == null || !itemExists.test(entry.reference()))) {
                problems.add(new Problem(false, "unknown-item", "item", String.valueOf(entry.reference())));
            }
        }

        DungeonReviveConfig revive = definition.reviveConfig();
        if (revive.mode() == ReviveMode.WITH_ITEM && revive.material() == null) {
            problems.add(new Problem(false, "revive-item", "item", String.valueOf(revive.itemMaterial())));
        }

        validateActions(definition.triggers(), problems);
        definition.rooms().forEach(room -> validateActions(room.events(), problems));
        return problems;
    }

    private void validateRooms(DungeonDefinition definition, List<Problem> problems) {

        if (!worldExists.test(definition.lobbyPoint().world())) {
            problems.add(new Problem(true, "lobby-world", "world", definition.lobbyPoint().world()));
        }
        if (definition.rooms().isEmpty()) {
            problems.add(new Problem(true, "no-rooms"));
        }

        Set<String> ids = new HashSet<>();
        for (DungeonRoom room : definition.rooms()) {
            if (!ids.add(room.id().toLowerCase(Locale.ROOT))) {
                problems.add(new Problem(false, "duplicate-room", "room", room.id()));
            }
            validateRoom(definition, room, problems);
        }
    }

    private void validateRoom(DungeonDefinition definition, DungeonRoom room, List<Problem> problems) {

        if (!worldExists.test(room.entryPoint().world())) {
            problems.add(new Problem(true, "room-world", "room", room.id(), "world", room.entryPoint().world()));
        }
        if (!definition.bounds().isEmpty() && !definition.bounds().containsBlock(room.entryPoint())) {
            problems.add(new Problem(false, "room-outside", "room", room.id()));
        }
        if (room.hasBoss() && !mobExists.test(room.bossMobId())) {
            problems.add(new Problem(true, "unknown-boss", "room", room.id(), "mob", room.bossMobId()));
        }

        for (DungeonWave wave : room.waves()) {
            if (wave.mobs().isEmpty()) {
                problems.add(new Problem(false, "empty-wave", "room", room.id(), "wave", wave.id()));
            }
            // Con que aparezca alguna criatura la oleada se puede jugar; sin ninguna, la sala no acabaría nunca.
            boolean playable = wave.mobs().stream().anyMatch(mob -> mobExists.test(mob.mobId()));
            for (DungeonWaveMob mob : wave.mobs()) {
                if (!mobExists.test(mob.mobId())) {
                    problems.add(new Problem(!playable, "unknown-mob", "room", room.id(), "wave", wave.id(),
                            "mob", mob.mobId()));
                }
            }
        }

        for (DungeonObjective objective : room.objectives()) {
            if (objective.type() == DungeonObjectiveType.ACTIVATE_MECHANISM && !objective.hasCoordinates()) {
                problems.add(new Problem(false, "mechanism-anywhere", "room", room.id()));
            }
        }
    }

    private void validateActions(Map<DungeonTrigger, List<DungeonAction>> triggers, List<Problem> problems) {
        triggers.forEach((trigger, actions) -> actions.stream()
                .filter(action -> !actionExists.test(action.type()))
                .forEach(action -> problems.add(new Problem(false, "unknown-action", "action", action.type(),
                        "trigger", trigger.name()))));
    }
}
