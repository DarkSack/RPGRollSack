package com.sack.rpgroll.combat.visual;

import com.sack.rpgroll.combat.model.HitShape;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Vector;

/** Dibuja con partículas el volumen de un golpe, para que se vea a quién alcanza. */
public final class Trail {

    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(0xE8EDF2), 0.7f);

    private Trail() {
    }

    public static void draw(HitShape shape, Location eye, Location feet) {
        World world = eye.getWorld();
        Vector look = eye.getDirection();
        switch (shape.type()) {
            case ARC -> arc(world, shape, eye, look);
            case THRUST -> thrust(world, shape, eye, look);
            case SLAM -> slam(world, shape, shape.slamCenter(feet.toVector(), look));
        }
    }

    private static void arc(World world, HitShape shape, Location eye, Vector look) {
        double radius = shape.reach() * 0.85;
        int steps = (int) Math.clamp(shape.angle() / 12, 4, 24);
        // Los cortes altos y estrechos se dibujan de arriba abajo; los anchos, de lado a lado.
        boolean vertical = shape.height() > 2.4 && shape.angle() <= 90;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps - 0.5;
            Vector at = vertical
                    ? look.clone().multiply(radius).setY(look.getY() * radius - 0.4 - t * shape.height())
                    : look.clone().rotateAroundY(Math.toRadians(t * shape.angle())).multiply(radius)
                            .add(new Vector(0, -0.4, 0));
            world.spawnParticle(Particle.DUST, eye.getX() + at.getX(), eye.getY() + at.getY(),
                    eye.getZ() + at.getZ(), 1, 0, 0, 0, 0, DUST);
        }
    }

    private static void thrust(World world, HitShape shape, Location eye, Vector look) {
        for (double d = 1; d <= shape.reach(); d += 0.35) {
            world.spawnParticle(Particle.DUST, eye.getX() + look.getX() * d, eye.getY() - 0.3 + look.getY() * d,
                    eye.getZ() + look.getZ() * d, 1, 0, 0, 0, 0, DUST);
        }
    }

    private static void slam(World world, HitShape shape, Vector center) {
        BlockData ground = center.toLocation(world).subtract(0, 0.2, 0).getBlock().getBlockData();
        if (ground.getMaterial().isAir()) {
            ground = Material.STONE.createBlockData();
        }
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * i / 8;
            world.spawnParticle(Particle.BLOCK, center.getX() + Math.cos(angle) * shape.radius() * 0.8,
                    center.getY() + 0.15, center.getZ() + Math.sin(angle) * shape.radius() * 0.8,
                    2, 0.1, 0.05, 0.1, 0, ground);
        }
    }
}
