package com.sack.rpgroll.workers.core.economy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.UUID;

class WagesWithoutVaultTest {

    /** Sin Vault, el primer salario paraba la tarea con NoClassDefFoundError. */
    @Test
    void aWageDoesNotFailWithoutVault() throws Exception {
        Class<?> service = new WithoutVault().loadClass(EconomyService.class.getName());
        Object paid = service.getMethod("charge", UUID.class, double.class)
                .invoke(service.getConstructor().newInstance(), UUID.randomUUID(), 50.0);
        assertEquals(true, paid, "sin economía no hay salario que cobrar");
    }

    /** Las pruebas sí traen Vault: este cargador lo esconde, como en un servidor que no lo tiene. */
    private static final class WithoutVault extends ClassLoader {

        WithoutVault() {
            super(WagesWithoutVaultTest.class.getClassLoader());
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
