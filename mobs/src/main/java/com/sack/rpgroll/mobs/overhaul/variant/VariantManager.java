package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Variantes cargadas de {@code variants/**.yml} (recursivo; archivos que
 * empiezan por "_" se ignoran) con un índice por tipo de entidad.
 */
public class VariantManager extends ContentManager<VariantDefinition> {

    private volatile Map<String, List<VariantDefinition>> byType = Map.of();

    public VariantManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "variants", "variante", new VariantParser(), true);
    }

    @Override
    public void initialize() {
        super.initialize();

        Map<String, List<VariantDefinition>> index = new HashMap<>();
        for (VariantDefinition variant : getAll()) {
            index.computeIfAbsent(variant.entityType(), key -> new ArrayList<>()).add(variant);
        }
        index.replaceAll((key, list) -> List.copyOf(list));
        byType = Map.copyOf(index);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

    public List<VariantDefinition> forType(String entityType) {
        return byType.getOrDefault(entityType.toUpperCase(Locale.ROOT), List.of());
    }

    public Map<String, List<VariantDefinition>> byType() {
        return byType;
    }

}
