package com.sack.rpgroll.combat.mastery;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un {@code <uuid>.yml} por jugador: {@code families.<familia>.xp/nodes/reset-at}. */
public final class MasteryStore {

    private final Path folder;

    public MasteryStore(Path folder) {
        this.folder = folder;
    }

    public Map<String, MasteryProfile> load(UUID player) throws IOException {

        Path file = folder.resolve(player + ".yml");
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (InvalidConfigurationException e) {
            throw new IOException(file + ": " + e.getMessage(), e);
        }
    }

    /** Lo que sale de {@link #serialize}. */
    static Map<String, MasteryProfile> parse(String text) throws InvalidConfigurationException {

        Map<String, MasteryProfile> out = new LinkedHashMap<>();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        ConfigurationSection families = yaml.getConfigurationSection("families");
        if (families == null) {
            return out;
        }
        for (String family : families.getKeys(false)) {
            ConfigurationSection f = families.getConfigurationSection(family);
            if (f == null) {
                continue;
            }
            MasteryProfile profile = new MasteryProfile();
            profile.xp(f.getDouble("xp"));
            profile.resetAt(f.getLong("reset-at"));
            ConfigurationSection nodes = f.getConfigurationSection("nodes");
            if (nodes != null) {
                nodes.getKeys(false).forEach(n -> profile.rank(n, nodes.getInt(n)));
            }
            out.put(family, profile);
        }
        return out;
    }

    /** El texto que se escribe: se prepara en el hilo principal y se escribe con {@link #write}. */
    public static String serialize(Map<String, MasteryProfile> families) {
        YamlConfiguration yaml = new YamlConfiguration();
        families.forEach((family, p) -> {
            if (p.isEmpty()) {
                return;
            }
            String at = "families." + family + ".";
            yaml.set(at + "xp", Math.round(p.xp() * 100) / 100.0);
            p.ranks().forEach((node, rank) -> yaml.set(at + "nodes." + node, rank));
            if (p.resetAt() > 0) {
                yaml.set(at + "reset-at", p.resetAt());
            }
        });
        return yaml.saveToString();
    }

    /** Escribe a un temporal y lo mueve: un corte a medias no deja el archivo roto. */
    public void write(UUID player, String text) throws IOException {
        Files.createDirectories(folder);
        Path file = folder.resolve(player + ".yml");
        Path tmp = folder.resolve(player + ".yml.tmp");
        Files.writeString(tmp, text, StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
