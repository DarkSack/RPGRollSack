package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.util.AtomicFiles;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Las parcelas del mundo de instancias y {@code instances/plots.yml}. Una parcela se crea solo si no hay ninguna libre
 * y aún no se llegó al tope, así que el archivo nunca tiene más parcelas que {@code max-instances}.
 */
public final class PlotRegistry {

    private final Path file;
    private final InstancesConfig config;
    private final List<Plot> plots = new ArrayList<>();

    public PlotRegistry(Path file, InstancesConfig config) {
        this.file = file;
        this.config = config;
        load();
    }

    /**
     * Toma una parcela para una corrida y la deja en {@link PlotState#BUILDING}: primero una libre de la misma
     * mazmorra (pegar encima no deja restos), luego cualquier libre y por último una nueva.
     *
     * @param perDungeonMax corridas a la vez de esta mazmorra; 0 o menos = solo el tope global
     * @param size          ancho, alto y largo de la plantilla
     * @return vacío si se llegó a un tope: el grupo hace cola
     */
    public Optional<Plot> allocate(String dungeonId, int perDungeonMax, int[] size, int minY) {

        long busy = plots.stream().filter(p -> p.state() != PlotState.FREE).count();
        long busyHere = plots.stream()
                .filter(p -> p.state() != PlotState.FREE && p.dungeonId().equalsIgnoreCase(dungeonId)).count();
        if (busy >= config.maxInstances() || (perDungeonMax > 0 && busyHere >= perDungeonMax)) {
            return Optional.empty();
        }

        Optional<Plot> free = plots.stream()
                .filter(p -> p.state() == PlotState.FREE && p.dungeonId().equalsIgnoreCase(dungeonId)).findFirst()
                .or(() -> plots.stream().filter(p -> p.state() == PlotState.FREE).findFirst());

        Plot plot = free.map(p -> p.rebuiltFor(dungeonId, size, minY))
                .orElseGet(() -> Plot.fresh(plots.size(), dungeonId, size, minY));
        put(plot);
        return Optional.of(plot);
    }

    public void setState(int index, PlotState state, UUID sessionId) {
        get(index).ifPresent(p -> put(p.with(state, sessionId)));
    }

    /** Libre para otra corrida; conserva lo que mide para limpiar al volver a pegar. */
    public void release(int index) {
        setState(index, PlotState.FREE, null);
    }

    public Optional<Plot> get(int index) {
        return index >= 0 && index < plots.size() ? Optional.of(plots.get(index)) : Optional.empty();
    }

    public List<Plot> all() {
        return List.copyOf(plots);
    }

    /** Caja que hay que escribir al pegar en esta parcela (ancho, alto, largo, Y mínima), aire incluido. */
    public int[] previousBox(int index) {
        return get(index).map(Plot::dirtyBox).orElse(null);
    }

    /**
     * Tras arrancar no hay corridas vivas: lo que se estaba pegando o jugando queda libre, salvo lo de una corrida
     * suspendida, que se guarda para retomarla.
     */
    public void recoverAfterStart(Set<UUID> suspendedSessionIds) {

        for (Plot plot : List.copyOf(plots)) {
            if (plot.state() == PlotState.FREE) {
                continue;
            }
            boolean waiting = plot.sessionId() != null && suspendedSessionIds.contains(plot.sessionId());
            put(waiting ? plot.with(PlotState.RESERVED, plot.sessionId()) : plot.with(PlotState.FREE, null));
        }
        save();
    }

    public void save() {

        YamlConfiguration yaml = new YamlConfiguration();
        for (Plot p : plots) {
            ConfigurationSection s = yaml.createSection("plots." + p.index());
            s.set("dungeon", p.dungeonId());
            s.set("state", p.state().name());
            s.set("session", p.sessionId() == null ? null : p.sessionId().toString());
            s.set("box", List.of(p.sizeX(), p.sizeY(), p.sizeZ(), p.minY()));
            s.set("dirty", List.of(p.dirtyX(), p.dirtyY(), p.dirtyZ(), p.dirtyMinY()));
        }

        try {
            AtomicFiles.write(file, yaml.saveToString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar " + file, e);
        }
    }

    private void load() {

        if (!Files.isRegularFile(file)) {
            return;
        }

        ConfigurationSection root = YamlConfiguration.loadConfiguration(file.toFile()).getConfigurationSection("plots");
        if (root == null) {
            return;
        }

        for (int i = 0; root.isConfigurationSection(String.valueOf(i)); i++) {
            ConfigurationSection s = root.getConfigurationSection(String.valueOf(i));
            List<Integer> box = s.getIntegerList("box");
            List<Integer> dirty = s.getIntegerList("dirty");
            if (box.size() != 4 || dirty.size() != 4) {
                break;
            }
            String session = s.getString("session");
            PlotState state;
            try {
                state = PlotState.valueOf(s.getString("state", "FREE"));
            } catch (IllegalArgumentException e) {
                state = PlotState.FREE;
            }
            plots.add(new Plot(i, s.getString("dungeon", ""), state, session == null ? null : UUID.fromString(session),
                    box.get(0), box.get(1), box.get(2), box.get(3), dirty.get(0), dirty.get(1), dirty.get(2),
                    dirty.get(3)));
        }
    }

    private void put(Plot plot) {
        if (plot.index() == plots.size()) {
            plots.add(plot);
        } else {
            plots.set(plot.index(), plot);
        }
    }
}
