package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.model.Quality;

import java.util.random.RandomGenerator;

/** Las reglas de crecer y cosechar. */
public final class CropLogic {

    private static final double WRONG_CLIMATE = 0.5;
    private static final double DRY = 0.6;
    private static final double WINTER = 0.5;
    private static final double SUMMER = 1.25;
    /** Lo que gana una trepadora con su enrejado. */
    public static final double CLIMBING = 1.25;
    private static final double BOOST = 1.5;
    private static final int YIELD = 2;
    /** Puntos de calidad: lo de siempre, y lo que suman el clima, el riego, el abono y la suerte. */
    private static final int PLAIN = 10;
    private static final int LIKED = 10;
    private static final int WATERED = 10;
    private static final int FINE = 20;
    private static final int LUCK = 10;

    private CropLogic() {
    }

    /**
     * @param liked si su clima le va bien
     * @param wet   si la tierra está húmeda; solo cuenta en la labrada
     */
    public static double speed(Crop crop, boolean liked, boolean wet, Soil soil, Plant plant) {
        return climate(liked) * water(crop, wet) * soil(soil) * (plant.boosted ? BOOST : 1);
    }

    public static double climate(boolean liked) {
        return liked ? 1 : WRONG_CLIMATE;
    }

    /** @param season null donde no hay estaciones */
    public static double season(Crop crop, Season season) {
        boolean hardy = crop.heat().contains(Climate.Heat.COLD);
        return season == Season.WINTER && !hardy ? WINTER : season == Season.SUMMER && !hardy && crop.heat().contains(Climate.Heat.WARM) ? SUMMER : 1;
    }

    public static double water(Crop crop, boolean wet) {
        return wet || !crop.bed().dries() ? 1 : DRY;
    }

    public static double soil(Soil soil) {
        return switch (soil.level()) {
            case POOR -> 0.75;
            case NORMAL -> 1;
            case RICH -> 1.15;
            case EXCELLENT -> 1.3;
        };
    }

    /** Lo que dura su etapa. */
    public static int ticks(Crop crop, Plant plant) {
        return plant.fruit ? crop.fruitTicks() : crop.stageTicks();
    }

    /**
     * @param maxStage hasta dónde puede crecer ahora: menos de {@link Crop#RIPE} si algo le quita el sitio
     * @return si cambió de etapa
     */
    public static boolean advance(Plant plant, Crop crop, long elapsed, double speed, int maxStage) {
        if (plant.ripe()) {
            return false;
        }
        int ticks = ticks(crop, plant);
        int before = plant.stage;
        plant.progress += elapsed * speed;
        while (plant.stage < maxStage && plant.progress >= ticks) {
            plant.progress -= ticks;
            plant.stage++;
        }
        // Lo que esperó sin sitio no se cobra después.
        plant.progress = plant.ripe() ? 0 : Math.min(plant.progress, ticks);
        return plant.stage != before;
    }

    /**
     * De qué calidad sale su cosecha; excelente, como mucho.
     *
     * @param extra los puntos que pone quien cosecha
     */
    public static Quality quality(Plant plant, Crop crop, boolean liked, boolean wet, Soil soil, double extra, RandomGenerator random) {
        int points = PLAIN + (liked ? LIKED : 0) + (wet || !crop.bed().dries() ? WATERED : 0) + (plant.fine ? FINE : 0)
                + switch (soil.level()) {
                    case POOR -> -10;
                    case NORMAL -> 0;
                    case RICH -> 10;
                    case EXCELLENT -> 20;
                };
        Quality out = Quality.of(points + extra + random.nextDouble(-LUCK, LUCK));
        return out.compareTo(Quality.EXCELLENT) > 0 ? Quality.EXCELLENT : out;
    }

    /** Quien se dedica al campo saca una más de cada cuatro veces. */
    public static int bonus(double extra, RandomGenerator random) {
        return extra > 0 && random.nextInt(4) == 0 ? 1 : 0;
    }

    /** La deja como queda tras cosecharla y dice cuánto dio; 0 si no estaba madura. */
    public static int harvest(Plant plant, Crop crop, Soil soil, RandomGenerator random) {
        if (!plant.ripe()) {
            return 0;
        }
        int amount = random.nextInt(crop.min(), crop.max() + 1);
        if (soil.level() == Soil.Level.EXCELLENT || soil.level() == Soil.Level.RICH && random.nextBoolean()) {
            amount++;
        }
        if (plant.rich) {
            amount += YIELD;
        }
        plant.rich = false;
        plant.fine = false;
        plant.boosted = false;
        plant.progress = 0;
        plant.stage = plant.fruit ? Crop.RIPE - 1 : Math.max(0, crop.regrow());
        return amount;
    }
}
