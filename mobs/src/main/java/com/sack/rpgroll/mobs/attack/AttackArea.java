package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;

import java.util.ArrayList;
import java.util.List;

/**
 * Dónde cae un ataque: queda fija al empezar el aviso. Todo en horizontal, y a {@link #HEIGHT} bloques de altura.
 *
 * @param dirX hacia dónde apunta, con {@code dirZ}: un vector de largo 1
 */
public record AttackArea(Shape shape, double x, double y, double z, double dirX, double dirZ, double size, double width,
        double angle, double inner) {

    private static final double HEIGHT = 3;

    public boolean contains(double px, double py, double pz) {

        double dx = px - x;
        double dz = pz - z;
        double distance = Math.hypot(dx, dz);
        double ahead = dx * dirX + dz * dirZ;
        if (Math.abs(py - y) > HEIGHT) {
            return false;
        }
        return switch (shape) {
            case CIRCLE, MARKS, SAFE -> distance <= size;
            case RING -> distance >= inner && distance <= size;
            case LINE -> ahead >= 0 && ahead <= size && Math.abs(dx * dirZ - dz * dirX) <= width / 2;
            case CONE -> distance <= size
                    && (distance < 0.5 || ahead / distance >= Math.cos(Math.toRadians(angle / 2)));
        };
    }

    /** Unos {@code points} puntos {@code {x, z}} del borde. */
    public List<double[]> outline(int points) {

        List<double[]> edge = new ArrayList<>();
        switch (shape) {
            case CIRCLE, MARKS, SAFE -> arc(edge, size, 360, points);
            case RING -> {
                arc(edge, size, 360, points);
                arc(edge, inner, 360, Math.max(4, points / 2));
            }
            case LINE -> {
                int side = Math.max(2, points / 2);
                for (int i = 0; i <= side; i++) {
                    edge.add(point(size * i / side, width / 2));
                    edge.add(point(size * i / side, -width / 2));
                }
                edge.add(point(size, 0));
            }
            case CONE -> {
                arc(edge, size, angle, Math.max(4, points / 2));
                double half = Math.toRadians(angle / 2);
                int side = Math.max(2, points / 4);
                for (int i = 0; i <= side; i++) {
                    double along = size * i / side;
                    edge.add(point(along * Math.cos(half), along * Math.sin(half)));
                    edge.add(point(along * Math.cos(half), -along * Math.sin(half)));
                }
            }
        }
        return edge;
    }

    private void arc(List<double[]> edge, double radius, double degrees, int points) {
        for (int i = 0; i < points; i++) {
            double at = Math.toRadians(-degrees / 2 + degrees * i / (degrees >= 360 ? points : points - 1));
            edge.add(point(radius * Math.cos(at), radius * Math.sin(at)));
        }
    }

    /** {@code ahead} bloques hacia donde apunta y {@code aside} a un lado. */
    private double[] point(double ahead, double aside) {
        return new double[] {x + dirX * ahead + dirZ * aside, z + dirZ * ahead - dirX * aside};
    }

}
