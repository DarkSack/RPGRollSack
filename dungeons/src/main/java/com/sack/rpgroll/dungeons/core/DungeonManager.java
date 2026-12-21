package com.sack.rpgroll.dungeons.core;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Carga las definiciones de dungeon desde plugins/RPGRoll-Dungeons/dungeons/**\/*.yml
 * (recursivo — admite subcarpetas de categoría) y permite registrarlas
 * por código vía {@link #register(DungeonDefinition)}.
 */
public class DungeonManager extends ContentManager<DungeonDefinition> {

    private final Map<String, DungeonDefinition> apiDungeons = new LinkedHashMap<>();
    /** Lo guardado con el editor desde la última carga: ya está en su archivo, así que al recargar manda el disco. */
    private final Map<String, DungeonDefinition> edited = new LinkedHashMap<>();

    public DungeonManager(JavaPlugin dungeonsPlugin) {
        super(owningPlugin(), new YamlLoader(dungeonsPlugin), "dungeons", "dungeon", new DungeonParser(), true);
    }

    public void register(DungeonDefinition dungeon) {
        apiDungeons.put(dungeon.id(), dungeon);
    }

    /** Pone en uso una mazmorra que el editor acaba de escribir en su archivo, sin esperar a recargar. */
    public void saved(DungeonDefinition dungeon) {
        apiDungeons.remove(dungeon.id());
        edited.put(dungeon.id(), dungeon);
    }

    @Override
    public void initialize() {
        super.initialize();
        edited.clear();
    }

    @Override
    public Optional<DungeonDefinition> get(String id) {
        DungeonDefinition inMemory = edited.getOrDefault(id, apiDungeons.get(id));
        return inMemory != null ? Optional.of(inMemory) : super.get(id);
    }

    @Override
    public boolean exists(String id) {
        return edited.containsKey(id) || apiDungeons.containsKey(id) || super.exists(id);
    }

    @Override
    public Collection<DungeonDefinition> getAll() {

        Map<String, DungeonDefinition> combined = new LinkedHashMap<>();
        super.getAll().forEach(dungeon -> combined.put(dungeon.id(), dungeon));
        combined.putAll(apiDungeons);
        combined.putAll(edited);

        return new ArrayList<>(combined.values());
    }

    @Override
    public int count() {
        return getAll().size();
    }

    /** El propio módulo: la carga se anuncia con su nombre y no hace falta el core. */
    private static JavaPlugin owningPlugin() {
        return JavaPlugin.getProvidingPlugin(DungeonManager.class);
    }

}
