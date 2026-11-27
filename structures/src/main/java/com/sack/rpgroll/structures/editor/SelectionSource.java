package com.sack.rpgroll.structures.editor;

import com.sack.rpgroll.structures.config.WorkbenchSettings.Size;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Selección de WorldEdit (o FAWE) de un jugador, por reflexión (sin depender de WorldEdit al compilar), como
 * {@code protect.WorldGuardApi}.
 * <p>
 * Doc oficial leída (javadoc de worldedit-core 7.4.0 en https://docs.enginehub.org/javadoc/com.sk89q.worldedit/ y
 * https://worldedit.enginehub.org/en/latest/api/): {@code LocalSession.getSelectionWorld()} (nullable) y
 * {@code LocalSession.getSelection(World) throws IncompleteRegionException}. El resto es la API estable de 7.x:
 * {@code WorldEdit.getInstance().getSessionManager().get(SessionOwner)}, {@code BukkitAdapter.adapt(Player)},
 * {@code Region.getMinimumPoint()/getMaximumPoint()} ({@code BlockVector3}: {@code x()} desde 7.3, {@code getX()}
 * antes) y {@code CuboidRegion}.
 */
public final class SelectionSource {

    /** Caja de la selección, esquinas incluidas. */
    public record Selection(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public Size size() {
            return new Size(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        }
    }

    /** {@code selection} o, si no se pudo, la clave de idioma del motivo. */
    public record Result(Selection selection, String reason) {}

    private SelectionSource() {
    }

    /**
     * Motivo para no crear (clave de idioma) o null: otro mundo que el del jugador, o más grande que el nivel más
     * alto. Solo mira números: se llama antes de leer ningún bloque.
     */
    public static String refusal(Selection s, String playerWorld, Map<WorkbenchTier, Size> max) {
        if (!s.world().equals(playerWorld)) {
            return "admin.create.other-world";
        }
        return StructureWriter.tierFor(s.size(), max).isEmpty() ? "admin.create.too-big" : null;
    }

    /** Hilo principal. La selección cúbica de {@code p}; sin WorldEdit, sin selección o no cúbica, el motivo. */
    public static Result of(Player p) {
        Plugin we = Bukkit.getPluginManager().getPlugin("WorldEdit");
        if (we == null || !we.isEnabled()) {
            we = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit");
        }
        if (we == null || !we.isEnabled()) {
            return new Result(null, "admin.create.no-worldedit");
        }
        ClassLoader cl = we.getClass().getClassLoader();
        try {
            Class<?> worldEdit = Class.forName("com.sk89q.worldedit.WorldEdit", true, cl);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, cl);
            Class<?> owner = Class.forName("com.sk89q.worldedit.session.SessionOwner", true, cl);
            Class<?> weWorld = Class.forName("com.sk89q.worldedit.world.World", true, cl);
            Class<?> cuboid = Class.forName("com.sk89q.worldedit.regions.CuboidRegion", true, cl);
            Method getManager = worldEdit.getMethod("getSessionManager");
            Object manager = getManager.invoke(worldEdit.getMethod("getInstance").invoke(null));
            Method get = getManager.getReturnType().getMethod("get", owner);
            Object session = get.invoke(manager, adapter.getMethod("adapt", Player.class).invoke(null, p));
            Object world = get.getReturnType().getMethod("getSelectionWorld").invoke(session);
            if (world == null) {
                return new Result(null, "admin.create.no-selection");
            }
            Object region;
            try {
                region = get.getReturnType().getMethod("getSelection", weWorld).invoke(session, world);
            } catch (InvocationTargetException e) {
                // IncompleteRegionException: falta una de las dos esquinas.
                return new Result(null, "admin.create.no-selection");
            }
            if (!cuboid.isInstance(region)) {
                return new Result(null, "admin.create.not-cuboid");
            }
            String name = (String) weWorld.getMethod("getName").invoke(world);
            Object min = cuboid.getMethod("getMinimumPoint").invoke(region);
            Object max = cuboid.getMethod("getMaximumPoint").invoke(region);
            return new Result(new Selection(name, axis(min, "x"), axis(min, "y"), axis(min, "z"), axis(max, "x"),
                    axis(max, "y"), axis(max, "z")), null);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            Bukkit.getLogger().warning("[RPGRoll-Structures] No se pudo leer la selección de WorldEdit: " + e);
            return new Result(null, "admin.create.no-worldedit");
        }
    }

    /** {@code BlockVector3.x()} (7.3+) o {@code getX()} (antes). */
    private static int axis(Object v, String a) throws ReflectiveOperationException {
        Method m;
        try {
            m = v.getClass().getMethod(a);
        } catch (NoSuchMethodException e) {
            m = v.getClass().getMethod("get" + a.toUpperCase());
        }
        return ((Number) m.invoke(v)).intValue();
    }
}
