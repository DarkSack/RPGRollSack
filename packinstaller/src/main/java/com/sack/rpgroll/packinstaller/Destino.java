package com.sack.rpgroll.packinstaller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/** Resuelve cada componente existente antes de leer o escribir el destino. */
final class Destino {

    private Destino() {}

    static Path resolver(Path raizReal, Path relativa) throws IOException {
        Path normal = relativa.normalize();
        if (normal.isAbsolute() || normal.toString().isEmpty() || normal.startsWith("..")) {
            throw new IOException("Destino fuera de la carpeta elegida: " + relativa);
        }

        Path actual = raizReal;
        for (int i = 0; i < normal.getNameCount(); i++) {
            actual = actual.resolve(normal.getName(i));
            BasicFileAttributes atributos;
            try {
                atributos = Files.readAttributes(actual, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException ausente) {
                return actual.getParent().resolve(normal.subpath(i, normal.getNameCount()));
            }

            // toRealPath también sigue junctions de Windows, que no se detectan con isSymbolicLink.
            actual = actual.toRealPath();
            if (!actual.startsWith(raizReal)) {
                throw new IOException("Destino fuera de la carpeta elegida: " + relativa);
            }
            boolean ultimo = i == normal.getNameCount() - 1;
            if (ultimo ? !atributos.isRegularFile() : !Files.isDirectory(actual)) {
                throw new IOException("El destino no es un archivo dentro de una carpeta válida: " + relativa);
            }
        }
        return actual;
    }
}
