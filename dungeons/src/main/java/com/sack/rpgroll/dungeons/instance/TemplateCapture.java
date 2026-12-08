package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.core.DungeonBounds;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.io.IOException;

/**
 * Guarda la caja {@code bounds} de una mazmorra como plantilla {@code .nbt}, con cofres y entidades. Se hace de una
 * vez: la prueba de la fase 3 capturó 120×60×160 en menos de un segundo sin límite de tamaño.
 */
public final class TemplateCapture {

    private TemplateCapture() {
    }

    /** @return milisegundos que tardó */
    public static long capture(DungeonBounds bounds, File out) throws IOException {

        long start = System.nanoTime();
        World world = Bukkit.getWorld(bounds.world());
        if (world == null) {
            throw new IOException("el mundo '" + bounds.world() + "' no está cargado");
        }
        int[] size = bounds.blockSize();
        Location origin = new Location(world, Math.floor(bounds.minX()), Math.floor(bounds.minY()),
                Math.floor(bounds.minZ()));

        Structure structure = Bukkit.getStructureManager().createStructure();
        // fill(a, b) deja fuera la esquina b: con el tamaño sale la caja completa.
        structure.fill(origin, new BlockVector(size[0], size[1], size[2]), true);

        File dir = out.getAbsoluteFile().getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("no se pudo crear " + dir);
        }
        File tmp = new File(dir, out.getName() + ".tmp");
        Bukkit.getStructureManager().saveStructure(tmp, structure);
        java.nio.file.Files.move(tmp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return (System.nanoTime() - start) / 1_000_000;
    }
}
