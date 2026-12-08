package com.sack.rpgroll.dungeons.structure;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;

import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.structure.Palette;
import org.bukkit.structure.Structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Una estructura del administrador ya girada y en espejo, como fuente para el pegado por tandas. Las coordenadas van
 * de 0 en adelante; {@code offset} dice dónde cae el (0,0,0) respecto al punto de pegado, así los bloques acaban en
 * el mismo sitio que con el pegado de un solo tick.
 */
public final class CustomBlockSource implements BlockSource {

    private final List<SourceBlock> blocks;
    private final int width;
    private final int height;
    private final int length;
    private final int offsetX;
    private final int offsetY;
    private final int offsetZ;

    private CustomBlockSource(List<int[]> positions, List<BlockData> data, List<BlockState> tiles) {

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] p : positions) {
            minX = Math.min(minX, p[0]);
            minY = Math.min(minY, p[1]);
            minZ = Math.min(minZ, p[2]);
            maxX = Math.max(maxX, p[0]);
            maxY = Math.max(maxY, p[1]);
            maxZ = Math.max(maxZ, p[2]);
        }
        if (positions.isEmpty()) {
            minX = minY = minZ = 0;
            maxX = maxY = maxZ = -1;
        }

        blocks = new ArrayList<>(positions.size());
        for (int i = 0; i < positions.size(); i++) {
            int[] p = positions.get(i);
            blocks.add(new SourceBlock(p[0] - minX, p[1] - minY, p[2] - minZ, data.get(i), tiles.get(i)));
        }
        width = maxX - minX + 1;
        height = maxY - minY + 1;
        length = maxZ - minZ + 1;
        offsetX = minX;
        offsetY = minY;
        offsetZ = minZ;
    }

    /**
     * Una CUSTOM: el ancla va al punto de pegado. Los caracteres de aire se escriben, como antes.
     *
     * @param parse estado de bloque a {@link BlockData}; nulo si no es válido (ese carácter se salta)
     */
    public static CustomBlockSource of(StructureDefinition def, StructureRotation rotation, Mirror mirror,
            Function<String, BlockData> parse) {

        Map<Character, BlockData> palette = new HashMap<>();
        def.palette().forEach((c, state) -> {
            BlockData d = parse.apply(state);
            if (d != null) {
                d.mirror(mirror);
                d.rotate(rotation);
                palette.put(c, d);
            }
        });

        List<int[]> positions = new ArrayList<>();
        List<BlockData> data = new ArrayList<>();
        List<BlockState> tiles = new ArrayList<>();
        List<List<String>> layers = def.layers();
        for (int y = 0; y < layers.size(); y++) {
            for (int z = 0; z < layers.get(y).size(); z++) {
                String row = layers.get(y).get(z);
                for (int x = 0; x < row.length(); x++) {
                    BlockData d = palette.get(row.charAt(x));
                    if (d == null) {
                        continue;
                    }
                    int[] rel = transform(x - def.anchorX(), z - def.anchorZ(), rotation, mirror);
                    positions.add(new int[] { rel[0], y - def.anchorY(), rel[1] });
                    data.add(d);
                    tiles.add(null);
                }
            }
        }
        return new CustomBlockSource(positions, data, tiles);
    }

    /**
     * Una NATIVE sin espejo, girada alrededor del punto de pegado como hace {@code Structure#place}. Trae también el
     * aire de la plantilla, que el pegado de Minecraft escribía.
     */
    public static CustomBlockSource ofNative(Structure structure, StructureRotation rotation) {

        List<int[]> positions = new ArrayList<>();
        List<BlockData> data = new ArrayList<>();
        List<BlockState> tiles = new ArrayList<>();
        if (structure.getPaletteCount() > 0) {
            Palette palette = structure.getPalettes().get(0);
            for (BlockState state : palette.getBlocks()) {
                int[] rel = transform(state.getX(), state.getZ(), rotation, Mirror.NONE);
                BlockData d = state.getBlockData().clone();
                d.rotate(rotation);
                positions.add(new int[] { rel[0], state.getY(), rel[1] });
                data.add(d);
                tiles.add(state instanceof TileState ? state : null);
            }
        }
        return new CustomBlockSource(positions, data, tiles);
    }

    /** Rotación y espejo en planta, con las mismas convenciones que el pegado de un solo tick. */
    static int[] transform(int relX, int relZ, StructureRotation rotation, Mirror mirror) {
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

    public int offsetX() {
        return offsetX;
    }

    public int offsetY() {
        return offsetY;
    }

    public int offsetZ() {
        return offsetZ;
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public int length() {
        return length;
    }

    @Override
    public List<SourceBlock> blocks() {
        return blocks;
    }
}
