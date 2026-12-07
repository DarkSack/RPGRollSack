package com.sack.rpgroll.dungeons.structure;

import com.sack.rpgroll.dungeons.structure.schematic.SchematicBridge;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.structure.Structure;
import org.bukkit.structure.StructureManager;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Pega una {@link StructureDefinition} en el mundo. Para CUSTOM recorre
 * paleta+capas bloque a bloque (con rotación/espejo propios); para NATIVE
 * delega enteramente en la API nativa de Structure Blocks de Paper
 * ({@link StructureManager}), que ya resuelve rotación/espejo/entidades;
 * para SCHEMATIC delega en {@link SchematicBridge} (WorldEdit), que a su
 * vez solo se toca si WorldEdit está instalado en el server.
 */
public class StructurePasteEngine {

    private final JavaPlugin dungeonsPlugin;

    public StructurePasteEngine(JavaPlugin dungeonsPlugin) {
        this.dungeonsPlugin = dungeonsPlugin;
    }

    public boolean place(StructureDefinition definition, Location origin, StructureRotation rotation, Mirror mirror) {

        if (origin.getWorld() == null) {
            return false;
        }

        return switch (definition.sourceType()) {
            case NATIVE -> placeNative(definition, origin, rotation, mirror);
            case SCHEMATIC -> placeSchematic(definition, origin, rotation, mirror);
            case CUSTOM -> placeCustom(definition, origin, rotation, mirror);
        };
    }

    private boolean placeCustom(StructureDefinition def, Location origin, StructureRotation rotation, Mirror mirror) {

        World world = origin.getWorld();
        int baseX = origin.getBlockX();
        int baseY = origin.getBlockY();
        int baseZ = origin.getBlockZ();

        Map<Character, BlockData> blocks = blockDataFor(def, rotation, mirror);
        List<List<String>> layers = def.layers();

        for (int y = 0; y < layers.size(); y++) {

            List<String> layer = layers.get(y);

            for (int z = 0; z < layer.size(); z++) {

                String row = layer.get(z);

                for (int x = 0; x < row.length(); x++) {

                    BlockData data = blocks.get(row.charAt(x));

                    if (data == null) {
                        continue;
                    }

                    int[] rel = transform(x - def.anchorX(), z - def.anchorZ(), rotation, mirror);

                    world.getBlockAt(baseX + rel[0], baseY + (y - def.anchorY()), baseZ + rel[1])
                            .setBlockData(data, false);
                }
            }
        }

        return true;
    }

    /**
     * Cada carácter de la paleta a su bloque, ya girado y en espejo. Un estado que Paper no acepta se salta, con
     * un aviso por carácter.
     */
    private Map<Character, BlockData> blockDataFor(StructureDefinition def, StructureRotation rotation,
            Mirror mirror) {

        Map<Character, BlockData> blocks = new HashMap<>();

        for (Map.Entry<Character, String> entry : def.palette().entrySet()) {
            try {
                BlockData data = Bukkit.createBlockData(entry.getValue());
                data.mirror(mirror);
                data.rotate(rotation);
                blocks.put(entry.getKey(), data);
            } catch (IllegalArgumentException e) {
                dungeonsPlugin.getLogger().warning("✘ Estructura '" + def.id() + "': el bloque '" + entry.getValue()
                        + "' (carácter '" + entry.getKey() + "') no es válido y no se pega.");
            }
        }

        return blocks;
    }

    /** Rotación/espejo 2D sobre el plano X/Z, mismas convenciones que {@link StructureRotation}/{@link Mirror}. */
    private int[] transform(int relX, int relZ, StructureRotation rotation, Mirror mirror) {

        if (mirror == Mirror.LEFT_RIGHT) {
            relX = -relX;
        }
        if (mirror == Mirror.FRONT_BACK) {
            relZ = -relZ;
        }

        return switch (rotation) {
            case CLOCKWISE_90 -> new int[] { -relZ, relX };
            case CLOCKWISE_180 -> new int[] { -relX, -relZ };
            case COUNTERCLOCKWISE_90 -> new int[] { relZ, -relX };
            default -> new int[] { relX, relZ };
        };
    }

    private boolean placeNative(StructureDefinition def, Location origin, StructureRotation rotation, Mirror mirror) {

        Structure structure = loadNative(def.id());

        if (structure == null) {
            return false;
        }

        structure.place(origin, true, rotation, mirror, 0, 1.0f, new Random());
        return true;
    }

    /** Tamaño real de una estructura NATIVE — solo se conoce tras cargar su .nbt. */
    public BlockVector nativeSize(String id) {
        Structure structure = loadNative(id);
        return structure != null ? structure.getSize() : null;
    }

    private boolean placeSchematic(StructureDefinition def, Location origin, StructureRotation rotation,
            Mirror mirror) {

        // El guard va en un método que NO menciona SchematicBridge: la JVM
        // carga los tipos de WorldEdit al verificar el método que los usa, o
        // sea antes de que un if dentro de ese mismo método llegue a correr.
        // Con el chequeo adentro reventaba con NoClassDefFoundError.
        if (!worldEditPresent()) {
            dungeonsPlugin.getLogger().warning("✘ No se puede pegar la structure '" + def.id()
                    + "' (SCHEMATIC): WorldEdit no está instalado/habilitado.");
            return false;
        }

        return doPlaceSchematic(def, origin, rotation, mirror);
    }

    /** ¿Está WorldEdit? Se pregunta por Bukkit para no tocar sus clases. */
    private boolean worldEditPresent() {
        return org.bukkit.Bukkit.getPluginManager().isPluginEnabled("WorldEdit");
    }

    /** Toca WorldEdit: solo se entra tras confirmar que está instalado. */
    private boolean doPlaceSchematic(StructureDefinition def, Location origin, StructureRotation rotation,
            Mirror mirror) {

        File file = schematicFile(def.id());

        if (!file.isFile()) {
            return false;
        }

        try {
            SchematicBridge.pasteFromFile(file, origin.getWorld(), origin, rotation, mirror);
            return true;
        } catch (Exception e) {
            dungeonsPlugin.getLogger().warning("✘ Error pegando schematic '" + def.id() + "': " + e.getMessage());
            return false;
        }
    }

    /** Tamaño real de una estructura SCHEMATIC — solo se conoce tras leer su .schem. Requiere WorldEdit. */
    public BlockVector schematicSize(String id) {

        if (!worldEditPresent()) {
            return null;
        }

        return doSchematicSize(id);
    }

    /** Toca WorldEdit: solo se entra tras confirmar que está instalado. */
    private BlockVector doSchematicSize(String id) {

        File file = schematicFile(id);

        if (!file.isFile()) {
            return null;
        }

        try {
            int[] size = SchematicBridge.readSize(file);
            return new BlockVector(size[0], size[1], size[2]);
        } catch (IOException e) {
            dungeonsPlugin.getLogger()
                    .warning("✘ No se pudo leer el schematic '" + id + "': " + e.getMessage());
            return null;
        }
    }

    public File schematicFile(String id) {
        return new File(dungeonsPlugin.getDataFolder(), "structures/" + id + ".schem");
    }

    private Structure loadNative(String id) {

        File file = nativeFile(id);

        if (!file.exists()) {
            return null;
        }

        StructureManager manager = dungeonsPlugin.getServer().getStructureManager();

        try {
            return manager.loadStructure(file);
        } catch (IOException e) {
            dungeonsPlugin.getLogger()
                    .warning("✘ No se pudo cargar la estructura nativa '" + id + "': " + e.getMessage());
            return null;
        }
    }

    public File nativeFile(String id) {
        return new File(dungeonsPlugin.getDataFolder(), "structures/" + id + ".nbt");
    }

}
