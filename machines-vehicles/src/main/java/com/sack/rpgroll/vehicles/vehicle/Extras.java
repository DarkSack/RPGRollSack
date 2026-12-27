package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;

import java.util.List;

/** Lo que hacen los módulos por su cuenta: placas solares, caldera, soporte vital, defensa, antorchas y avisador. */
final class Extras {
    private final VehicleService service;

    Extras(VehicleService service) {
        this.service = service;
    }

    /** Las placas solares cargan también aparcado. {@code ticks}: los que pasaron desde la última vez. */
    void sun(World w, Vehicle v, int ticks) {
        double solar = v.stats().sum("solar");
        if (solar <= 0 || v.energy >= v.battery() || !w.isDayTime() || w.hasStorm()) return;
        Block roof = w.getBlockAt((int) Math.floor(v.x), Math.min(w.getMaxHeight() - 1, (int) Math.floor(v.y + v.def.height() + 1)), (int) Math.floor(v.z));
        if (roof.getLightFromSky() < 15) return;
        v.energy = Math.min(v.battery(), v.energy + (long) (solar * ticks));
        service.changed(v);
    }

    /** Cada segundo mientras está en marcha: el sol y el motor. */
    void power(World w, Vehicle v) {
        sun(w, v, 20);
        burn(w, v);
    }

    /** Con piloto, cada tick. */
    void tick(World w, Vehicle v, Player pilot, int phase, double moved) {
        if (phase % 20 == 0) power(w, v);
        if (phase % 40 == 0) for (ModuleDef m : v.fitted()) m.effects().forEach((k, level) -> {
            PotionEffectType type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(k));
            if (type != null) pilot.addPotionEffect(new PotionEffect(type, 260, level - 1, true, false, true)); // con menos de 10 s la visión nocturna parpadea
        });
        if (phase % 5 == 0 && v.speed > 2 && v.stats().has("ram")) ram(w, v, pilot);
        if (phase % 12 == 0 && v.speed < 0 && v.stats().has("beep")) w.playSound(v.body.root().getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, .6f, 1.4f);
        if (v.stats().has("torches")) torch(w, v, pilot, moved);
    }

    /** Quema lo que diga su módulo en cuanto cabe la energía entera de una pieza. */
    private void burn(World w, Vehicle v) {
        for (ModuleDef m : v.fitted()) {
            int each = v.fluid == null ? 0 : m.fuels().getOrDefault(v.fluid, 0);
            long mB = each == 0 ? 0 : Math.min(Math.min(100, v.mB), (v.battery() - v.energy) / each);
            if (mB > 0) {
                v.mB -= mB;
                if (v.mB == 0) v.fluid = null;
                v.energy += mB * each;
                service.changed(v);
            }
            long gain = (long) m.stat("burn", 0);
            if (gain <= 0 || v.battery() - v.energy < gain) continue;
            for (int i = 0; i < v.inputs(); i++) {
                ItemStack s = v.cargo().get(i);
                if (s.isEmpty() || s.hasItemMeta() || !m.items().has(s.getType())) continue;
                v.cargo().extract(i, 1, false); // la energía y el combustible van en la misma fila: se guardan juntos
                v.energy += gain;
                service.changed(v);
                w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, v.x, v.y + v.def.height(), v.z, 3, .2, .1, .2, .01);
                break;
            }
        }
    }

    private void ram(World w, Vehicle v, Player pilot) {
        double rad = Math.toRadians(v.yaw), at = v.def.length() / 2 + .4, x = v.x - Math.sin(rad) * at, z = v.z + Math.cos(rad) * at, r = v.def.width() / 2 + .3;
        for (Entity e : w.getNearbyEntities(new BoundingBox(x - r, v.y, z - r, x + r, v.y + 2, z + r), Enemy.class::isInstance)) {
            if (!(e instanceof LivingEntity mob)) continue;
            mob.damage(v.stats().sum("ram"), pilot);
            mob.setVelocity(mob.getVelocity().add(new org.bukkit.util.Vector(-Math.sin(rad) * .6, .35, Math.cos(rad) * .6)));
        }
    }

    /** Deja atrás una antorcha de la bodega cada tantos bloques, si está oscuro. */
    private void torch(World w, Vehicle v, Player pilot, double moved) {
        v.sinceTorch += Math.max(0, moved);
        if (v.sinceTorch < v.stats().sum("torches")) return;
        v.sinceTorch = 0;
        double rad = Math.toRadians(v.yaw), at = v.def.length() / 2 + .7;
        Block b = w.getBlockAt((int) Math.floor(v.x + Math.sin(rad) * at), (int) Math.floor(v.y + .1), (int) Math.floor(v.z - Math.cos(rad) * at));
        if (!b.isEmpty() || b.getLightLevel() > 7 || !b.getRelative(BlockFace.DOWN).getType().isOccluding()) return;
        for (int i = 0; i < v.cargo().size(); i++) {
            if (v.cargo().get(i).getType() != Material.TORCH) continue;
            if (!Protection.canPlace(pilot, List.of(b), null)) return;
            v.cargo().extract(i, 1, false);
            service.placed(v);
            b.setType(Material.TORCH);
            return;
        }
    }
}
