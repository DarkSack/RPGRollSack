package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lo que hay en una estación. Lo cambian {@link StationLogic} y el servicio; los menús solo lo leen. */
public final class StationState<S> {

    /** Los huecos de salida de una estación con recetas. */
    public static final int OUTPUTS = 9;
    public static final int QUEUE = 4;

    private final StationKind kind;
    private final UUID owner;
    private final List<Order<S>> queue = new ArrayList<>();
    private final List<S> outputs;
    private Access access = Access.OWNER;
    private final Map<UUID, String> trusted = new LinkedHashMap<>();
    private final List<Chain<S>> chains = new ArrayList<>();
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
        this.outputs = new ArrayList<>(Collections.nCopies(kind.slots(), null));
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

    /** Los huecos de salida, o las baldas de una despensa, con null en los vacíos. */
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

    /** Quién abre una despensa. */
    public enum Access { OWNER, TRUSTED, PUBLIC }

    public Access access() {
        return access;
    }

    /** Las personas de confianza de su dueño, con el nombre que tenían al añadirlas. */
    public Map<UUID, String> trusted() {
        return Collections.unmodifiableMap(trusted);
    }

    /** Los pedidos en cadena que guarda una despensa. */
    public List<Chain<S>> chains() {
        return Collections.unmodifiableList(chains);
    }

    void access(Access value) {
        access = value;
        touch();
    }

    /** Con null deja de serlo. */
    void trust(UUID player, String name) {
        if (name == null) {
            trusted.remove(player);
        } else {
            trusted.put(player, name);
        }
        touch();
    }

    void add(Chain<S> chain) {
        chains.add(chain);
        touch();
    }

    void remove(Chain<S> chain) {
        chains.remove(chain);
        touch();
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

    void touch() {
        revision++;
    }
}
