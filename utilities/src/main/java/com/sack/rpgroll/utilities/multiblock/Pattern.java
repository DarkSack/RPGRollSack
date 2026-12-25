package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * La forma de una máquina de varios bloques. Las caras van en el orden de {@code BlockPos.neighbours()}; el frente es
 * siempre lateral (0 a 3).
 *
 * @param left   columnas a la izquierda del controlador, mirando el frente
 * @param pieces el id que toca en cada casilla, sin el controlador ni los huecos
 */
public record Pattern(int width, int height, int depth, int left, Map<Cell, String> pieces) {
    /** Respecto al controlador, mirando su frente: x a la derecha, y arriba, z hacia el fondo. */
    public record Cell(int x, int y, int z) {}

    private static final int MAX = 7;
    private static final char CONTROLLER = 'C';
    private static final char HOLE = ' ';
    /** Por frente: hacia dónde queda, en x y z, la derecha de quien lo mira. */
    private static final int[][] RIGHT = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    /** Por frente: hacia dónde crece el fondo. */
    private static final int[][] BACK = {{0, 1}, {0, -1}, {-1, 0}, {1, 0}};

    public Pattern {
        pieces = Collections.unmodifiableMap(new LinkedHashMap<>(pieces)); // con su orden: el fantasma y las pruebas lo agradecen
    }

    /**
     * De abajo arriba, del frente al fondo y como la ve quien mira el frente.
     *
     * @return null si no vale: capas o filas desiguales, más de 7, una letra sin pieza, ninguna pieza, o no hay una sola
     *         {@code C}, en la capa de abajo y en la fila del frente
     */
    public static Pattern parse(List<List<String>> layers, Map<Character, String> pieces) {
        if (layers.isEmpty() || layers.getFirst().isEmpty()) return null;
        int height = layers.size();
        int depth = layers.getFirst().size();
        String front = layers.getFirst().getFirst();
        int width = front.length();
        int middle = front.indexOf(CONTROLLER);
        if (width > MAX || height > MAX || depth > MAX || middle < 0) return null;
        Map<Cell, String> cells = new LinkedHashMap<>();
        for (int y = 0; y < height; y++) {
            if (layers.get(y).size() != depth) return null;
            for (int z = 0; z < depth; z++) {
                String row = layers.get(y).get(z);
                if (row.length() != width) return null;
                for (int x = 0; x < width; x++) {
                    char c = row.charAt(x);
                    if (c == HOLE || y == 0 && z == 0 && x == middle) continue;
                    String piece = c == CONTROLLER ? null : pieces.get(c);
                    if (piece == null) return null;
                    cells.put(new Cell(x - middle, y, z), piece);
                }
            }
        }
        return cells.isEmpty() ? null : new Pattern(width, height, depth, middle, cells);
    }

    /** Cada casilla en el mundo con el id que toca, sin el controlador. */
    public Map<BlockPos, String> at(BlockPos controller, int front) {
        Map<BlockPos, String> out = new LinkedHashMap<>();
        pieces.forEach((c, id) -> out.put(place(c, controller, front), id));
        return out;
    }

    private static BlockPos place(Cell c, BlockPos o, int front) {
        return new BlockPos(o.world(), o.x() + c.x() * RIGHT[front][0] + c.z() * BACK[front][0], o.y() + c.y(),
                o.z() + c.x() * RIGHT[front][1] + c.z() * BACK[front][1]);
    }

    /** Las posiciones de fuera que tocan esa cara del conjunto, una vez cada una; primero, la del controlador si es de fuera. */
    public List<BlockPos> outside(BlockPos controller, int front, int face) {
        Set<BlockPos> body = new LinkedHashSet<>();
        body.add(controller);
        body.addAll(at(controller, front).keySet());
        List<BlockPos> out = new ArrayList<>(); // dos casillas distintas no comparten el vecino de una misma cara
        for (BlockPos p : body) {
            BlockPos n = p.neighbours().get(face);
            if (!body.contains(n)) out.add(n);
        }
        return out;
    }
}
