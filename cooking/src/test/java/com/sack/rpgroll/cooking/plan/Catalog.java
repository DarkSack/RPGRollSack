package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.nio.file.Path;

/** El catálogo entero del diseño, para probar la lógica con cadenas de verdad. */
public final class Catalog {

    private static ContentRegistry content;

    private Catalog() {
    }

    public static synchronized ContentRegistry get() {
        if (content == null) {
            content = ContentRegistry.load(Path.of("src/test/resources/catalogo"),
                    ref -> ref.type().equals("minecraft"));
        }
        return content;
    }
}
