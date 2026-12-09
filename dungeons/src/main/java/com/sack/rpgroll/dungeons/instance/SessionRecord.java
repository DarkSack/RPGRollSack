package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.util.AtomicFiles;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Lo que hace falta para retomar una corrida instanciada tras un reinicio o con todo el grupo fuera. El avance dentro
 * de la sala no se guarda: se retoma desde el principio de la sala del checkpoint.
 *
 * @param sharedLivesRemaining -1 si la mazmorra no usa vidas compartidas
 * @param elapsedMillis        tiempo jugado; no corre mientras está suspendida
 */
public record SessionRecord(UUID sessionId, String dungeonId, String difficultyId, int plotIndex, List<UUID> members,
        int checkpointRoomIndex, int retriesUsed, int sharedLivesRemaining, long elapsedMillis,
        Map<UUID, Double> damageContribution) {

    public SessionRecord {
        members = List.copyOf(members);
        damageContribution = Map.copyOf(damageContribution);
    }

    public Path file(Path dir) {
        return dir.resolve(sessionId + ".yml");
    }

    public void save(Path dir) throws IOException {

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("dungeon", dungeonId);
        yaml.set("difficulty", difficultyId);
        yaml.set("plot", plotIndex);
        yaml.set("members", members.stream().map(UUID::toString).toList());
        yaml.set("checkpoint", checkpointRoomIndex);
        yaml.set("retries", retriesUsed);
        yaml.set("shared-lives", sharedLivesRemaining);
        yaml.set("elapsed", elapsedMillis);
        damageContribution.forEach((id, amount) -> yaml.set("damage." + id, amount));
        AtomicFiles.write(file(dir), yaml.saveToString().getBytes(StandardCharsets.UTF_8));
    }

    /** Vacío si falta algo o no se entiende: esa corrida no se puede retomar. */
    public static Optional<SessionRecord> load(Path file) {

        try {
            String name = file.getFileName().toString();
            UUID sessionId = UUID.fromString(name.substring(0, name.length() - ".yml".length()));
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
            if (!yaml.isString("dungeon") || !yaml.isInt("plot") || !yaml.isList("members")) {
                return Optional.empty();
            }

            List<UUID> members = new ArrayList<>();
            for (String id : yaml.getStringList("members")) {
                members.add(UUID.fromString(id));
            }
            Map<UUID, Double> damage = new LinkedHashMap<>();
            ConfigurationSection section = yaml.getConfigurationSection("damage");
            if (section != null) {
                for (String id : section.getKeys(false)) {
                    damage.put(UUID.fromString(id), section.getDouble(id));
                }
            }

            return Optional.of(new SessionRecord(sessionId, yaml.getString("dungeon"),
                    yaml.getString("difficulty", ""), yaml.getInt("plot"), members, yaml.getInt("checkpoint"),
                    yaml.getInt("retries"), yaml.getInt("shared-lives", -1), yaml.getLong("elapsed"), damage));
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            return Optional.empty();
        }
    }
}
