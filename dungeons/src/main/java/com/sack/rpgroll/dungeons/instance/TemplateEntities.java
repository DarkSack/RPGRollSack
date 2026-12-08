package com.sack.rpgroll.dungeons.instance;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.structure.Structure;

import java.io.File;
import java.io.IOException;

/**
 * Las entidades decorativas de una plantilla (marcos, soportes, cuadros…). Las criaturas vivas que se colaron en la
 * captura no se crean: la mazmorra pone sus propios mobs.
 */
public final class TemplateEntities {

    private TemplateEntities() {
    }

    /** @return cuántas se crearon */
    public static int spawn(File template, World world, int ox, int oy, int oz) throws IOException {
        return spawn(Bukkit.getStructureManager().loadStructure(template), world, ox, oy, oz,
                StructureRotation.NONE);
    }

    /** Giradas alrededor del origen como hace {@code Structure#place}. */
    public static int spawn(Structure structure, World world, int ox, int oy, int oz, StructureRotation rotation) {

        int count = 0;
        for (Entity e : structure.getEntities()) {
            if (!decorative(e)) {
                continue;
            }
            Location rel = e.getLocation();
            double[] p = rotate(rel.getX(), rel.getZ(), rotation);
            Location at = new Location(world, ox + p[0], oy + rel.getY(), oz + p[1], rel.getYaw() + yaw(rotation),
                    rel.getPitch());
            org.bukkit.entity.EntitySnapshot snapshot = e.createSnapshot();
            if (snapshot != null && snapshot.createEntity(at) != null) {
                count++;
            }
        }
        return count;
    }

    static boolean decorative(Entity e) {
        return !(e instanceof Player) && (!(e instanceof LivingEntity) || e instanceof ArmorStand);
    }

    /** Igual que el giro de posiciones de entidades de Minecraft con pivote en el origen. */
    static double[] rotate(double x, double z, StructureRotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> new double[] { 1 - z, x };
            case CLOCKWISE_180 -> new double[] { 1 - x, 1 - z };
            case COUNTERCLOCKWISE_90 -> new double[] { z, 1 - x };
            default -> new double[] { x, z };
        };
    }

    private static float yaw(StructureRotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> 90f;
            case CLOCKWISE_180 -> 180f;
            case COUNTERCLOCKWISE_90 -> 270f;
            default -> 0f;
        };
    }
}
