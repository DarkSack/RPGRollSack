package com.sack.rpgroll.mobs.core;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Locale;

/** En qué archivo de {@code mobs/} guarda el editor cada criatura. */
public final class MobFiles {

    private MobFiles() {
    }

    /** Un id nuevo es también el nombre de su archivo: sin barras ni puntos, y sin «_» delante, que no se carga. */
    public static boolean isId(String id) {
        return id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*");
    }

    /**
     * El archivo del que se cargó {@code id}, esté en la carpeta que esté y se llame como se llame, o
     * {@code <categoría>/<id>.yml} si aún no tiene. Guardar en otro dejaba dos con el mismo id, y al recargar mandaba
     * cualquiera de los dos.
     */
    public static File of(File mobs, MobCategory category, String id) {
        File loaded = find(mobs, id);
        return loaded != null ? loaded : new File(mobs, category.name().toLowerCase(Locale.ROOT) + "/" + id + ".yml");
    }

    private static File find(File folder, String id) {
        File[] files = folder.listFiles();
        if (files == null) {
            return null;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                File found = find(file, id);
                if (found != null) {
                    return found;
                }
            } else if (file.getName().toLowerCase(Locale.ROOT).endsWith(".yml") && !file.getName().startsWith("_")
                    && id.equals(YamlConfiguration.loadConfiguration(file).getString("id"))) {
                return file;
            }
        }
        return null;
    }
}
