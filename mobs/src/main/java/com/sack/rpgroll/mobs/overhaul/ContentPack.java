package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.common.resource.ResourceSync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Copia a RPGRoll-Mobs las criaturas que otro plugin trae en su jar, sin pisar lo que el dueño editó. */
public final class ContentPack {

    /** Carpetas de contenido: las mismas en un jar y en {@code plugins/RPGRoll-Mobs/}. */
    public static final List<String> FOLDERS = List.of("mobs", "regions", "variants", "behaviors", "traits",
            "loot-tables", "spawn-rules", "models", "elites", "encounters", "ai");

    private ContentPack() {
    }

    /** @return cuántos archivos de contenido trae el jar */
    public static int copy(Path jarFile, Path mobsFolder) throws IOException {

        ResourceSync sync = new ResourceSync(mobsFolder);
        int found = 0;

        try (JarFile jar = new JarFile(jarFile.toFile())) {
            for (JarEntry entry : (Iterable<JarEntry>) jar.stream()::iterator) {
                String name = entry.getName();
                if (entry.isDirectory() || name.contains("..") || !name.contains("/")
                        || !FOLDERS.contains(name.substring(0, name.indexOf('/')))) {
                    continue;
                }
                try (InputStream in = jar.getInputStream(entry)) {
                    sync.sync(name, in.readAllBytes());
                }
                found++;
            }
        }

        sync.save();
        return found;
    }

}
