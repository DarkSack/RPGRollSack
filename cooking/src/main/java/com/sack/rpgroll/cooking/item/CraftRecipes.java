package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Las recetas de la mesa de crafteo: los bloques {@code craft:} de los ítems. Sus claves van en el espacio de Cooking, que es
 * por donde {@link VanillaGuard} sabe que pueden gastar ítems nuestros.
 */
public final class CraftRecipes {

    private static final List<String> FOLDERS = List.of("stations", "utensils", "ingredients", "foods");

    /** @param rows de una a tres filas; el espacio es un hueco */
    public record Shape(String item, List<String> rows, Map<Character, ItemRef> keys, int amount) {
    }

    /** El registro de recetas del servidor. */
    public interface Table {
        void add(NamespacedKey key, Shape shape);

        void remove(NamespacedKey key);
    }

    private final Table table;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public CraftRecipes(Table table) {
        this.table = table;
    }

    /** Las que están mal escritas se saltan: el resto del ítem carga igual. */
    public static List<Shape> read(Path folder) {
        List<Shape> out = new ArrayList<>();
        for (String name : FOLDERS) {
            Path dir = folder.resolve(name);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".yml")).sorted().toList()) {
                    YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
                    for (String id : yaml.getKeys(false)) {
                        ConfigurationSection craft = yaml.getConfigurationSection(id + ".craft");
                        if (craft != null) {
                            shape(id, craft, out);
                        }
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    private static void shape(String id, ConfigurationSection craft, List<Shape> out) {
        List<String> rows = craft.getStringList("shape");
        ConfigurationSection keys = craft.getConfigurationSection("keys");
        if (rows.isEmpty() || rows.size() > 3 || keys == null
                || rows.stream().anyMatch(r -> r.isEmpty() || r.length() > 3 || r.length() != rows.getFirst().length())) {
            return;
        }
        Map<Character, ItemRef> refs = new HashMap<>();
        try {
            for (String key : keys.getKeys(false)) {
                refs.put(key.charAt(0), ItemRef.parse(keys.getString(key)));
            }
        } catch (IllegalArgumentException e) {
            return;
        }
        if (rows.stream().flatMapToInt(String::chars).allMatch(c -> c == ' ' || refs.containsKey((char) c))) {
            out.add(new Shape(id, rows, Map.copyOf(refs), Math.clamp(craft.getInt("amount", 1), 1, 64)));
        }
    }

    /** Quita las de antes y pone estas; vale también si el servidor ya borró las de antes. */
    public void register(Collection<Shape> shapes) {
        unregister();
        for (Shape shape : shapes) {
            NamespacedKey key = new NamespacedKey(CookingItems.NAMESPACE, "craft/" + shape.item());
            table.add(key, shape);
            registered.add(key);
        }
    }

    public void unregister() {
        registered.forEach(table::remove);
        registered.clear();
    }

    public List<NamespacedKey> keys() {
        return List.copyOf(registered);
    }
}
