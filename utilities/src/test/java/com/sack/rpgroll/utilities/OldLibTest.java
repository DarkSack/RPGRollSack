package com.sack.rpgroll.utilities;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Con una Lib anterior a la 1.1.19 no existen los contenedores de otros plugins, y el plugin tiene que cargar igual. */
class OldLibTest {
    @Test void pluginLoadsWithoutItemContainers() {
        ClassLoader old = new ClassLoader(OldLibTest.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("com.sack.rpgroll.common.block.ItemContainer")) throw new ClassNotFoundException(name);
                if (!name.startsWith("com.sack.rpgroll.utilities.")) return super.loadClass(name, resolve);
                synchronized (getClassLoadingLock(name)) {
                    Class<?> known = findLoadedClass(name);
                    if (known != null) return known;
                    try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                        if (in == null) throw new ClassNotFoundException(name);
                        byte[] code = in.readAllBytes();
                        return defineClass(name, code, 0, code.length);
                    } catch (IOException e) {
                        throw new ClassNotFoundException(name, e);
                    }
                }
            }
        };
        assertDoesNotThrow(() -> Class.forName(UtilitiesPlugin.class.getName(), true, old));
    }
}
