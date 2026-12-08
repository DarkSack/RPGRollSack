package com.sack.rpgroll.dungeons.structure;

import com.sack.rpgroll.dungeons.instance.BlockPaster;
import com.sack.rpgroll.dungeons.instance.PastePlan;
import com.sack.rpgroll.dungeons.instance.TemplateEntities;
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
import java.util.Random;

/**
 * Pega una {@link StructureDefinition} en el mundo. CUSTOM y NATIVE se pegan
 * repartidas entre ticks con {@link BlockPaster} (rotación/espejo propios
 * para CUSTOM; NATIVE con espejo sigue usando el pegado de una vez de
 * {@link StructureManager}); para SCHEMATIC delega en {@link SchematicBridge}
 * (WorldEdit), que a su vez solo se toca si WorldEdit está instalado en el
 * server. {@code place} devuelve en cuanto empieza el pegado.
 */
public class StructurePasteEngine {

    private final JavaPlugin dungeonsPlugin;
    private final BlockPaster paster;

    public StructurePasteEngine(JavaPlugin dungeonsPlugin, int blocksPerTick) {
        this.dungeonsPlugin = dungeonsPlugin;
        this.paster = new BlockPaster(dungeonsPlugin, blocksPerTick);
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

        CustomBlockSource source = CustomBlockSource.of(def, rotation, mirror, state -> parse(def, state));
        pasteInTicks(def, origin, source, null);
        return true;
    }

    /** Un estado de bloque que Paper no acepta se salta, con un aviso. */
    private BlockData parse(StructureDefinition def, String state) {
        try {
            return Bukkit.createBlockData(state);
        } catch (IllegalArgumentException e) {
            dungeonsPlugin.getLogger().warning("✘ Estructura '" + def.id() + "': el bloque '" + state
                    + "' no es válido y no se pega.");
            return null;
        }
    }

    /**
     * Pega repartido entre ticks (sin aire alrededor) y, si hay plantilla, crea después sus entidades decorativas.
     */
    private void pasteInTicks(StructureDefinition def, Location origin, CustomBlockSource source,
            Runnable afterBlocks) {

        long start = System.currentTimeMillis();
        paster.paste(origin.getWorld(), origin.getBlockX() + source.offsetX(), origin.getBlockY() + source.offsetY(),
                origin.getBlockZ() + source.offsetZ(), new PastePlan(source, null), percent -> {
                }, () -> {
                    if (afterBlocks != null) {
                        afterBlocks.run();
                    }
                    dungeonsPlugin.getLogger().info("✔ Estructura '" + def.id() + "' pegada: "
                            + source.blocks().size() + " bloques en " + (System.currentTimeMillis() - start) + " ms.");
                });
    }

    private boolean placeNative(StructureDefinition def, Location origin, StructureRotation rotation, Mirror mirror) {

        Structure structure = loadNative(def.id());

        if (structure == null) {
            return false;
        }

        // Con espejo se queda el pegado de Minecraft (un tick): su espejo no usa la convención de las CUSTOM.
        if (mirror != Mirror.NONE) {
            structure.place(origin, true, rotation, mirror, 0, 1.0f, new Random());
            return true;
        }

        World world = origin.getWorld();
        pasteInTicks(def, origin, CustomBlockSource.ofNative(structure, rotation), () -> TemplateEntities.spawn(
                structure, world, origin.getBlockX(), origin.getBlockY(), origin.getBlockZ(), rotation));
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
