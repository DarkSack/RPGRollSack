package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.nio.file.Path;

/** El contenido que va en el jar. */
public final class Bundled {

    private static ContentRegistry content;

    private Bundled() {
    }

    public static synchronized ContentRegistry get() {
        if (content == null) {
            content = ContentRegistry.load(Path.of("src/main/resources"), ref -> ref.type().equals("minecraft"));
        }
        return content;
    }
}
