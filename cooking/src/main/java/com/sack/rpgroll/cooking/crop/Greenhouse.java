package com.sack.rpgroll.cooking.crop;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Un invernadero, mirado desde su controlador.
 *
 * @param inside lo de dentro; vacío si no vale
 * @param where  el bloque que lo estropea, o null si no es uno solo
 * @param glass  de sus paredes, cuánto es cristal, de 0 a 100
 */
public record Greenhouse(State state, Set<Block> inside, Block where, int width, int height, int depth, int glass) {

    /** Bloques por dentro, como mucho. */
    public static final int SIDE = 9;
    public static final int HEIGHT = 6;
    /** Lo menos que ha de tener de cristal en las paredes. */
    public static final int GLASS = 50;

    public enum State {
        CLOSED,
        /** Tiene un hueco, o es mayor de lo que cabe. */
        OPEN,
        /** Una parte del techo no es de cristal. */
        ROOF,
        WALLS,
        /** Parte está en un chunk sin cargar. */
        UNLOADED
    }

    public enum Cell {
        /** Aire, plantas y todo lo que no cierra. */
        EMPTY, GLASS, WALL,
        /** Tierra y agua: cierran, pero no son pared. */
        SOIL, UNLOADED
    }

    private static final List<BlockFace> FACES = List.of(BlockFace.DOWN, BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST,
            BlockFace.UP);

    public boolean closed() {
        return state == State.CLOSED;
    }

    private static Greenhouse bad(State state, Block where, int glass) {
        return new Greenhouse(state, Set.of(), where, 0, 0, 0, glass);
    }

    /** Recorre el hueco en que está el controlador. No carga chunks. */
    public static Greenhouse scan(Block controller, Function<Block, Cell> look) {
        Map<Block, Block> from = new HashMap<>(Map.of(controller, controller));
        List<Block> queue = new ArrayList<>(List.of(controller));
        Set<Block> glass = new HashSet<>();
        Set<Block> wall = new HashSet<>();
        int[] min = {controller.getX(), controller.getY(), controller.getZ()};
        int[] max = min.clone();
        for (int i = 0; i < queue.size(); i++) {
            Block at = queue.get(i);
            for (BlockFace face : FACES) {
                Block next = at.getRelative(face);
                if (from.containsKey(next)) {
                    continue;
                }
                Cell cell = look.apply(next);
                if (cell == Cell.UNLOADED) {
                    return bad(State.UNLOADED, null, 0);
                }
                if (cell != Cell.EMPTY) {
                    if (face.getModY() == 0 && cell != Cell.SOIL) {
                        (cell == Cell.GLASS ? glass : wall).add(next);
                    }
                    continue;
                }
                from.put(next, at);
                queue.add(next);
                int[] xyz = {next.getX(), next.getY(), next.getZ()};
                for (int axis = 0; axis < 3; axis++) {
                    min[axis] = Math.min(min[axis], xyz[axis]);
                    max[axis] = Math.max(max[axis], xyz[axis]);
                    if (max[axis] - min[axis] >= (axis == 1 ? HEIGHT : SIDE)) {
                        return bad(State.OPEN, hole(next, controller, from, look), 0);
                    }
                }
            }
        }
        for (Block at : queue) { // el techo es lo que tapa la celda más alta de cada columna
            Block above = at.getRelative(BlockFace.UP);
            if (!from.containsKey(above) && look.apply(above) != Cell.GLASS && top(at, max[1], from)) {
                return bad(State.ROOF, above, 0);
            }
        }
        int percent = glass.size() * 100 / Math.max(1, glass.size() + wall.size());
        return percent < GLASS ? bad(State.WALLS, null, percent) : new Greenhouse(State.CLOSED, Set.copyOf(queue), null,
                max[0] - min[0] + 1, max[1] - min[1] + 1, max[2] - min[2] + 1, percent);
    }

    /** Si por encima de esa celda no hay otra de dentro: un cofre o un estante no son techo. */
    private static boolean top(Block at, int highest, Map<Block, Block> inside) {
        Block above = at.getRelative(BlockFace.UP);
        for (int y = at.getY() + 2; y <= highest; y++) {
            above = above.getRelative(BlockFace.UP);
            if (inside.containsKey(above)) {
                return false;
            }
        }
        return true;
    }

    /** Por dónde se sale: en el camino hacia fuera, el primer paso entre dos bloques que cierran, uno de ellos de cristal. */
    private static Block hole(Block out, Block controller, Map<Block, Block> from, Function<Block, Cell> look) {
        Block found = null;
        for (Block at = out; !at.equals(controller); at = from.get(at)) {
            if (between(at, look, BlockFace.NORTH, BlockFace.SOUTH) || between(at, look, BlockFace.EAST, BlockFace.WEST)
                    || between(at, look, BlockFace.UP, BlockFace.DOWN)) {
                found = at;
            }
        }
        return found;
    }

    private static boolean between(Block at, Function<Block, Cell> look, BlockFace one, BlockFace other) {
        Cell a = look.apply(at.getRelative(one));
        Cell b = look.apply(at.getRelative(other));
        return (a == Cell.GLASS || b == Cell.GLASS) && a != Cell.EMPTY && b != Cell.EMPTY && a != Cell.UNLOADED && b != Cell.UNLOADED;
    }
}
