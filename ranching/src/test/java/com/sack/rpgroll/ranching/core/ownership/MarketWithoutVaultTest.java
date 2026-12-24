package com.sack.rpgroll.ranching.core.ownership;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MarketWithoutVaultTest {

    /** Sin Vault, el menú del animal fallaba con NoClassDefFoundError al enseñar un precio. */
    @Test
    void aPriceIsShownWithoutVault() throws Exception {
        Class<?> market = new WithoutVault().loadClass(AnimalMarket.class.getName());
        assertEquals("12.50", market.getMethod("format", double.class).invoke(null, 12.5));
    }

    /** Las pruebas sí traen Vault: este cargador lo esconde, como en un servidor que no lo tiene. */
    private static final class WithoutVault extends ClassLoader {

        WithoutVault() {
            super(MarketWithoutVaultTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("net.milkbowl.")) {
                throw new ClassNotFoundException(name);
            }
            if (!name.startsWith("com.sack.")) {
                return super.loadClass(name, resolve);
            }
            Class<?> loaded = findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }
            try (var in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (in == null) {
                    throw new ClassNotFoundException(name);
                }
                byte[] bytes = in.readAllBytes();
                return defineClass(name, bytes, 0, bytes.length);
            } catch (java.io.IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }
}
