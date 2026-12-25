package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.function.Function;

/** El fantasma con entidades que solo ve quien lo pidió y que no se guardan con el mundo. */
public final class BukkitGhost implements Ghost.View {
    private static final float PIECE = 0.5f;
    private static final float BLOCKED = 1.02f; // un pelo más grande que lo que estorba

    private final Plugin plugin;
    private final Function<String, ItemStack> icon;

    /** @param icon un ítem nuevo de ese tipo, o null si ya no existe */
    public BukkitGhost(Plugin plugin, Function<String, ItemStack> icon) {
        this.plugin = plugin;
        this.icon = icon;
    }

    @Override public Object show(Player p, BlockPos at, String piece, boolean blocked) {
        World w = Bukkit.getWorld(at.world());
        ItemStack item = blocked ? null : icon.apply(piece);
        if (w == null || !blocked && item == null) return null;
        Display out;
        if (blocked) {
            float edge = (1 - BLOCKED) / 2;
            out = w.spawn(new Location(w, at.x(), at.y(), at.z()), BlockDisplay.class, e -> {
                hidden(e, BLOCKED, new Vector3f(edge, edge, edge));
                e.setBlock(Material.RED_STAINED_GLASS.createBlockData());
                e.setGlowing(true);
                e.setGlowColorOverride(Color.RED);
            });
        } else {
            out = w.spawn(new Location(w, at.x() + 0.5, at.y() + 0.5, at.z() + 0.5), ItemDisplay.class, e -> {
                hidden(e, PIECE, new Vector3f());
                e.setItemStack(item);
                e.setBrightness(new Display.Brightness(15, 15));
            });
        }
        p.showEntity(plugin, out);
        return out;
    }

    /** Antes de aparecer: que nadie lo vea y que no se guarde. */
    private static void hidden(Display e, float scale, Vector3f move) {
        e.setPersistent(false);
        e.setVisibleByDefault(false);
        e.setTransformation(new Transformation(move, new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f()));
    }

    @Override public void hide(Object shown) {
        if (shown instanceof Entity e) e.remove();
    }
}
