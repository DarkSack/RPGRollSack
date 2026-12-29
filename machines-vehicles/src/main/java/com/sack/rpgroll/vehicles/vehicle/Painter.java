package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Pinta rayas en la carretera mientras avanza. */
final class Painter {
    /** La raya a medias: dónde empezó y hasta dónde se ve ya. */
    static final class Stroke {
        double x, y, z, shown;
        float yaw;
        Block over;
        ItemDisplay entity;
        Marks.Line kind;
        int rgb;
    }

    private final Marks marks;

    Painter(Marks marks) { this.marks = marks; }

    /** Deja la raya como esté; la siguiente empieza de nuevo. */
    static void lift(Vehicle v) { v.stroke = null; }

    void paint(World w, Vehicle v, Player p, SlotType at, int now, int steer) {
        ModuleDef tool = v.module(at);
        if (v.stroke != null && (v.stroke.kind != v.line() || v.stroke.rgb != v.linePaint().rgb || v.stroke.entity != null && !v.stroke.entity.isValid())) lift(v);
        if (v.speed < .2) {
            v.status = "on";
            return;
        }
        // Sin tocar el volante se endereza solo: a mano no sale una raya recta
        double off = ArmMath.off(v.yaw, Math.round(v.yaw / 45f) * 45f);
        if (steer == 0 && Math.abs(off) < 6) v.yaw += (float) Math.clamp(off, -1.5, 1.5);
        double rad = Math.toRadians(v.yaw), back = v.def.length() / 2 + .35, x = v.x + Math.sin(rad) * back, z = v.z - Math.cos(rad) * back;
        if (Math.abs(ArmMath.off(v.yaw, Math.round(v.yaw / 90f) * 90f)) < .01) { // y va a la mitad o al borde de un bloque: así empalma con la de ayer
            if (Math.abs(Math.sin(rad)) > .5) z = Math.round(z * 2) / 2.0;
            else x = Math.round(x * 2) / 2.0;
        }
        Block b = floor(w, v, x, z);
        if (b == null) {
            stop(v, "no_road");
            return;
        }
        double y = marks.surface(b);
        Stroke s = v.stroke;
        boolean fresh = s == null || !b.equals(s.over);
        if (fresh && marks.painted(w, x, y, z, v.yaw, s == null ? null : s.entity)) {
            stop(v, "painted");
            return;
        }
        if (fresh && !Protection.canPlace(p, List.of(b), null)) {
            stop(v, "protected");
            return;
        }
        long cost = (long) tool.stat("drain", 0);
        if (v.energy < cost) {
            stop(v, "no_energy");
            return;
        }
        if (s != null && Math.abs(s.y - y) > .01) s = null; // cambió de altura: otra pieza
        if (s == null) {
            if (marks.full(b)) {
                stop(v, "too_many");
                return;
            }
            s = v.stroke = start(v, x, y, z);
        }
        s.over = b;
        v.status = "painting";
        double length = Math.hypot(x - s.x, z - s.z), more = length - s.shown;
        boolean end = length >= Marks.LONGEST || Math.abs(ArmMath.off(s.yaw, v.yaw)) > 8;
        if (length < .5 || more < .5 && !end) return;
        v.dye -= more * (s.kind == Marks.Line.DOUBLE ? 2 : s.kind == Marks.Line.DASH ? .5 : 1);
        if (v.dye < 0 && !dip(v, tool)) {
            v.dye = 0;
            v.drill = false;
            lift(v);
            Arms.note(v, now, "no_dye");
            return;
        }
        v.energy -= cost;
        float yaw = (float) Math.toDegrees(Math.atan2(-(x - s.x), z - s.z));
        if (s.entity == null) s.entity = marks.line(w, s.x, y, s.z, yaw, length, s.kind, s.rgb);
        else Marks.stretch(s.entity, s.x, s.z, yaw, length, s.kind, s.rgb);
        s.shown = length;
        w.spawnParticle(Particle.CLOUD, x, y + .15, z, 1, .05, 0, .05, 0);
        if (now % 10 == 0) w.playSound(s.entity.getLocation(), Sound.ITEM_BRUSH_BRUSHING_GENERIC, .5f, 1.4f);
        if (end) { // la siguiente sigue justo donde acaba esta
            v.stroke = start(v, x, y, z);
            v.stroke.over = b;
        }
    }

    private static Stroke start(Vehicle v, double x, double y, double z) {
        Stroke s = new Stroke();
        s.x = x;
        s.y = y;
        s.z = z;
        s.yaw = v.yaw;
        s.kind = v.line();
        s.rgb = v.linePaint().rgb;
        return s;
    }

    private static void stop(Vehicle v, String why) {
        lift(v);
        v.status = why;
    }

    /** El suelo bajo la boquilla: en una cuesta queda medio bloque por encima o por debajo de las ruedas. */
    private Block floor(World w, Vehicle v, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
        for (double down : new double[] {-.95, -.45, .05, .55, 1.05}) {
            Block b = w.getBlockAt(bx, (int) Math.floor(v.y - down), bz);
            if (!Double.isNaN(marks.surface(b))) return b;
        }
        return null;
    }

    /** Gasta un tinte de la bodega; falso si no queda del color elegido. */
    private static boolean dip(Vehicle v, ModuleDef tool) {
        for (int i = 0; i < v.cargo().size(); i++) {
            ItemStack s = v.cargo().get(i);
            if (s.getType() != v.linePaint().dye || s.hasItemMeta()) continue;
            v.cargo().extract(i, 1, false);
            v.dye += tool.stat("rate", 8);
            return true;
        }
        return false;
    }
}
