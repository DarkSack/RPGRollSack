package com.sack.rpgroll.mobs.flight;

/** Cuándo sube, cuándo baja y qué lo tira. Solo decide: quien lo mueve es {@code FlightService}. */
public final class Flight {

    public enum Stage {
        GROUND, RISING, AIR, LANDING, STUNNED;

        public boolean up() {
            return this == RISING || this == AIR;
        }
    }

    private static final double CLEAR_TO_TAKE_OFF = 5;
    private static final double CLEAR_TO_STAY = 2;
    private static final double TOUCHED = 0.6;
    /** Lo que espera a que acabe su ataque antes de bajar. */
    private static final long ATTACK_GRACE = 3000;
    private static final long LONGEST_RISE = 3000;
    private static final long LONGEST_LANDING = 5000;

    private final FlightDefinition definition;
    private Stage stage = Stage.GROUND;
    /** Desde cuándo está así; {@code -1}, desde la próxima vez que se le pregunte. */
    private long since = -1;
    private double hurt;
    private boolean hurry;

    public Flight(FlightDefinition definition) {
        this.definition = definition;
    }

    public Stage stage() {
        return stage;
    }

    public FlightDefinition definition() {
        return definition;
    }

    /**
     * @param clearAbove bloques libres por encima de su cabeza
     * @param altitude   bloques entre sus pies y el suelo
     * @param attacking  si está avisando o dando un ataque
     */
    public Stage next(long now, double clearAbove, double altitude, boolean attacking) {

        if (since < 0) {
            since = now;
        }
        long elapsed = now - since;

        switch (stage) {
            case GROUND -> {
                if ((hurry || elapsed >= definition.groundMillis()) && clearAbove >= CLEAR_TO_TAKE_OFF && !attacking) {
                    hurt = 0;
                    enter(Stage.RISING, now);
                }
            }
            case RISING -> {
                if (altitude >= definition.height() - 1 || elapsed >= LONGEST_RISE) {
                    enter(Stage.AIR, now);
                }
            }
            case AIR -> {
                if (clearAbove <= CLEAR_TO_STAY
                        || elapsed >= definition.airMillis() + (attacking ? ATTACK_GRACE : 0)) {
                    enter(Stage.LANDING, now);
                }
            }
            case LANDING -> {
                if (altitude <= TOUCHED || elapsed >= LONGEST_LANDING) {
                    enter(Stage.GROUND, now);
                }
            }
            case STUNNED -> {
                if (elapsed >= definition.stunnedMillis()) {
                    enter(Stage.GROUND, now);
                }
            }
        }
        return stage;
    }

    /** Daño recibido, en % de su vida. En el suelo no cuenta. */
    public void hurt(double percent) {
        if (!stage.up() || definition.knockDownPercent() <= 0) {
            return;
        }
        hurt += percent;
        if (hurt >= definition.knockDownPercent()) {
            enter(Stage.STUNNED, -1);
        }
    }

    /** Despega en cuanto pueda, sin esperar a que se cumpla su tiempo abajo. Aturdida o en el aire no hace nada. */
    public void rise() {
        hurry = stage == Stage.GROUND;
    }

    /** Baja ya. En el suelo no hace nada. */
    public void land() {
        if (stage.up()) {
            enter(Stage.LANDING, -1);
        }
    }

    private void enter(Stage next, long now) {
        stage = next;
        since = now;
        hurry = false;
    }

}
