package com.sack.rpgroll.items.core;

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
 * Carga las definiciones de ítem desde plugins/RPGRoll-Items/packs/**\/*.yml
 * (recursivo — cada subcarpeta directa de packs/ es un "pack"/colección,
 * ej. packs/sword/, packs/armor/)
 * y permite además registrar ítems por código —
 * {@code api.items().registerItemType(...)} de la filosofía del addon,
 * expuesto acá como {@link #register(ItemDefinition)}. Sobrevive a
 * {@link #reload()}.
 */
public class ItemManager extends ContentManager<ItemDefinition> {

    private final Map<String, ItemDefinition> apiItems = new LinkedHashMap<>();

    public ItemManager(JavaPlugin itemsPlugin) {
        super(owningPlugin(), new YamlLoader(itemsPlugin), "packs", "ítem", new ItemParser(), true);
    }

    public void register(ItemDefinition item) {
        apiItems.put(item.id(), item);
    }

    @Override
    public Optional<ItemDefinition> get(String id) {
        // El archivo manda, como en getAll(): es lo que ve y edita el dueño.
        return super.get(id).or(() -> Optional.ofNullable(apiItems.get(id)));
    }

    @Override
    public boolean exists(String id) {
        return apiItems.containsKey(id) || super.exists(id);
    }

    @Override
    public Collection<ItemDefinition> getAll() {

        List<ItemDefinition> combined = new ArrayList<>(super.getAll());

        for (ItemDefinition item : apiItems.values()) {
            if (!super.exists(item.id())) {
                combined.add(item);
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
        return JavaPlugin.getProvidingPlugin(ItemManager.class);
    }

}
