package com.sack.rpgroll.mobs.core;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Carga las definiciones de mob desde plugins/RPGRoll-Mobs/mobs/**\/*.yml
 * (recursivo — admite subcarpetas de categoría) y permite registrarlas por
 * código — {@code api.mobs().registerMob(...)} de la filosofía del addon,
 * expuesto acá como {@link #register(MobDefinition)}.
 */
public class MobManager extends ContentManager<MobDefinition> {

    private final Map<String, MobDefinition> apiMobs = new LinkedHashMap<>();
    private final DefinitionIndex index = new DefinitionIndex();

    public MobManager(JavaPlugin mobsPlugin) {
        super(owningPlugin(), new YamlLoader(mobsPlugin), "mobs", "mob", new MobParser(), true);
    }

    public void register(MobDefinition mob) {
        apiMobs.put(mob.id(), mob);
        index.rebuild(getAll());
    }

    @Override
    public void initialize() {
        super.initialize();
        index.rebuild(getAll());
    }

    /** Definiciones con aparición natural del tipo dado (M05). */
    public List<MobDefinition> naturalFor(String entityType) {
        return index.naturalFor(entityType);
    }

    @Override
    public Optional<MobDefinition> get(String id) {
        // El archivo manda, como en getAll(): es lo que ve y edita el dueño.
        return super.get(id).or(() -> Optional.ofNullable(apiMobs.get(id)));
    }

    @Override
    public boolean exists(String id) {
        return apiMobs.containsKey(id) || super.exists(id);
    }

    @Override
    public Collection<MobDefinition> getAll() {

        List<MobDefinition> combined = new ArrayList<>(super.getAll());

        for (MobDefinition mob : apiMobs.values()) {
            if (!super.exists(mob.id())) {
                combined.add(mob);
            }
        }

        return combined;
    }

    @Override
    public int count() {
        return getAll().size();
    }

    /** El propio módulo: la carga se anuncia con su nombre y no hace falta el core. */
    private static JavaPlugin owningPlugin() {
        return JavaPlugin.getProvidingPlugin(MobManager.class);
    }

}
