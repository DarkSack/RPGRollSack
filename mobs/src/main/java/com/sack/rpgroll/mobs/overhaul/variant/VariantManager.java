package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Variantes cargadas de {@code variants/**.yml} (recursivo; archivos que
 * empiezan por "_" se ignoran) con un índice por tipo de entidad.
 */
public class VariantManager extends ContentManager<VariantDefinition> {

    private volatile Map<String, List<VariantDefinition>> byType = Map.of();
    private volatile Map<String, VariantDefinition> active = Map.of();
    private FaunaSettings fauna = FaunaSettings.OFF;

    public VariantManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "variants", "variante", new VariantParser(), true);
    }

    @Override
    public void initialize() {
        super.initialize();
        refresh();
    }

    /** Qué pueden cambiar las variantes de animales ({@code overhaul.fauna}). */
    public void fauna(FaunaSettings fauna) {
        this.fauna = fauna;
        refresh();
    }

    private void refresh() {

        Map<String, VariantDefinition> all = new LinkedHashMap<>();
        for (VariantDefinition variant : super.getAll()) {
            all.put(variant.id(), fauna.apply(variant));
        }
        active = Collections.unmodifiableMap(all);

        byType = index(getAll());
    }

    /** Las que pueden sustituir a una criatura vanilla, por tipo: las originales no están. */
    static Map<String, List<VariantDefinition>> index(Collection<VariantDefinition> variants) {

        Map<String, List<VariantDefinition>> index = new HashMap<>();
        for (VariantDefinition variant : variants) {
            if (variant.original()) {
                continue;
            }
            index.computeIfAbsent(variant.entityType(), key -> new ArrayList<>()).add(variant);
        }
        index.replaceAll((key, list) -> List.copyOf(list));
        return Map.copyOf(index);
    }

    @Override
    public Optional<VariantDefinition> get(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(active.get(id));
    }

    @Override
    public Collection<VariantDefinition> getAll() {
        return active.values();
    }

    /** Las variantes tal como están en su archivo, con lo que config.yml tenga apagado (para el validador). */
    public Collection<VariantDefinition> written() {
        return super.getAll();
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
