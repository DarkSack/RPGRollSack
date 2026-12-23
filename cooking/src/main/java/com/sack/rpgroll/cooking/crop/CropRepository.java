package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.item.CookingItems;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo plantado en los chunks cargados. Cada chunk guarda lo suyo en una sola clave de su PDC. */
public final class CropRepository {

    private static final NamespacedKey KEY = new NamespacedKey(CookingItems.NAMESPACE, "crops");

    private final Map<Chunk, Field> loaded = new HashMap<>();

    /** Lo de ese chunk, o null si no hay nada. */
    Field get(Chunk chunk) {
        return loaded.get(chunk);
    }

    Field getOrCreate(Chunk chunk) {
        return loaded.computeIfAbsent(chunk, c -> new Field());
    }

    List<Chunk> loaded() {
        return List.copyOf(loaded.keySet());
    }

    /** @return lo que tenía guardado, o null */
    Field load(Chunk chunk) {
        byte[] bytes = chunk.getPersistentDataContainer().get(KEY, PersistentDataType.BYTE_ARRAY);
        if (bytes != null) {
            loaded.put(chunk, CropCodec.read(bytes));
        }
        return loaded.get(chunk);
    }

    /** Uno bloqueado no se reescribe: sus bytes son de una versión que los entiende. */
    void save(Chunk chunk) {
        Field field = loaded.get(chunk);
        if (field == null || field.locked) {
            return;
        }
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        if (field.plants.isEmpty() && field.soils.isEmpty()) {
            loaded.remove(chunk);
            pdc.remove(KEY);
        } else {
            pdc.set(KEY, PersistentDataType.BYTE_ARRAY, CropCodec.write(field));
        }
    }

    Field unload(Chunk chunk) {
        save(chunk);
        return loaded.remove(chunk);
    }
}
