package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Lo que hay en una estación. Lo cambian {@link StationLogic} y el servicio; los menús solo lo leen. */
public final class StationState<S> {

    public static final int OUTPUTS = 9;
    public static final int QUEUE = 4;

    private final StationKind kind;
    private final UUID owner;
    private final List<Order<S>> queue = new ArrayList<>();
    private final List<S> outputs = new ArrayList<>(Collections.nCopies(OUTPUTS, null));
    private int water;
    private int milk;
    private int fuel;
    private S utensil;
    private Running<S> running;
    private long lastTick;
    private long revision;

    public StationState(StationKind kind, UUID owner) {
        this.kind = kind;
        this.owner = owner;
    }

    public StationKind kind() {
        return kind;
    }

    public UUID owner() {
        return owner;
    }

    public int water() {
        return water;
    }

    public int milk() {
        return milk;
    }

    /** Ticks de fuego que quedan. */
    public int fuel() {
        return fuel;
    }

    /** El utensilio puesto, o null. */
    public S utensil() {
        return utensil;
    }

    public List<Order<S>> queue() {
        return Collections.unmodifiableList(queue);
    }

    /** La tanda en marcha, o null. */
    public Running<S> running() {
        return running;
    }

    /** Los 9 huecos de salida, con null en los vacíos. */
    public List<S> outputs() {
        return Collections.unmodifiableList(outputs);
    }

    public long lastTick() {
        return lastTick;
    }

    /** Sube con cada cambio, menos con el avance de una tanda: quien pulsa con una revisión vieja no ve lo que hay. */
    public long revision() {
        return revision;
    }

    void water(int value) {
        water = value;
        touch();
    }

    void milk(int value) {
        milk = value;
        touch();
    }

    void fuel(int value) {
        fuel = value;
        touch();
    }

    void burn(int ticks) {
        fuel -= ticks;
    }

    void utensil(S value) {
        utensil = value;
        touch();
    }

    void output(int slot, S value) {
        outputs.set(slot, value);
        touch();
    }

    /** Pone o, con null, quita el pedido de esa posición. */
    void order(int index, Order<S> order) {
        if (order == null) {
            queue.remove(index);
        } else {
            queue.set(index, order);
        }
        touch();
    }

    void add(Order<S> order) {
        queue.add(order);
        touch();
    }

    void running(Running<S> value) {
        running = value;
        touch();
    }

    void progress(int done) {
        running = running.at(done);
    }

    void lastTick(long value) {
        lastTick = value;
    }

    private void touch() {
        revision++;
    }
}
