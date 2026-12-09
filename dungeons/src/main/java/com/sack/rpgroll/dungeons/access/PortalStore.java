package com.sack.rpgroll.dungeons.access;

import com.sack.rpgroll.dungeons.util.AtomicFiles;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@code instances/portals.yml}: los portales en el orden en que se crearon (el primero gana si se solapan). */
public final class PortalStore {

    private final Path file;
    private final List<Portal> portals = new ArrayList<>();

    public PortalStore(Path file) {
        this.file = file;
        if (!Files.isRegularFile(file)) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("No se pudo leer " + file + ": " + e.getMessage(), e);
        }
        ConfigurationSection section = yaml.getConfigurationSection("portals");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection p = section.getConfigurationSection(id);
            List<Integer> min = p.getIntegerList("min");
            List<Integer> max = p.getIntegerList("max");
            if (min.size() == 3 && max.size() == 3) {
                portals.add(new Portal(id, p.getString("dungeon", ""), p.getString("world", ""), min.get(0),
                        min.get(1), min.get(2), max.get(0), max.get(1), max.get(2)));
            }
        }
    }

    /** Uno con el mismo id se reemplaza en su sitio. */
    public void add(Portal portal) {
        int index = indexOf(portal.id());
        if (index >= 0) {
            portals.set(index, portal);
        } else {
            portals.add(portal);
        }
        save();
    }

    public boolean remove(String id) {
        int index = indexOf(id);
        if (index < 0) {
            return false;
        }
        portals.remove(index);
        save();
        return true;
    }

    public List<Portal> list() {
        return List.copyOf(portals);
    }

    public Optional<Portal> at(Location location) {
        return portals.stream().filter(p -> p.contains(location)).findFirst();
    }

    private int indexOf(String id) {
        for (int i = 0; i < portals.size(); i++) {
            if (portals.get(i).id().equalsIgnoreCase(id)) {
                return i;
            }
        }
        return -1;
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Portal p : portals) {
            String key = "portals." + p.id();
            yaml.set(key + ".dungeon", p.dungeonId());
            yaml.set(key + ".world", p.world());
            yaml.set(key + ".min", List.of(p.minX(), p.minY(), p.minZ()));
            yaml.set(key + ".max", List.of(p.maxX(), p.maxY(), p.maxZ()));
        }
        try {
            Files.createDirectories(file.getParent());
            AtomicFiles.write(file, yaml.saveToString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
