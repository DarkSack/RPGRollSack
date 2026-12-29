package com.sack.rpgroll.utilities.order;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.order.Plan.Step;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Un pedido y por dónde va. Se guarda entero en los datos de su procesador: así viaja con su ítem y va siempre en la misma
 * transacción que lo que lleva dentro. Solo hilo principal.
 */
public final class Order {
    /** GATHERING: reúne los materiales. DELIVERING: guarda lo que lleva, acabado o cancelado. */
    public enum State { GATHERING, WORKING, DELIVERING }

    /** Por qué está parado ahora mismo; no se guarda. LOST: falta algo que ya no va a llegar. */
    public enum Why { NONE, ENERGY, LIQUID, UNLOADED, MACHINE, SPACE, LOST, RECIPE }

    /** Una máquina que trabaja para él, por su sitio. {@code n}: las veces que se le dieron de ese paso y aún no se han recogido. */
    public record Out(BlockPos at, int step, long n) {}

    /** Dónde está parado y qué falta. {@code reason} afina el porqué; {@code what} es un líquido o una clase de máquina; {@code at}, si es una. */
    public record Spot(String reason, String what, BlockPos at) {}

    /** Lo que cabe en una columna TEXT de MySQL, con margen para los demás datos y los acentos. */
    static final int LONGEST = 40_000;
    private static final Gson GSON = new Gson();

    /** Como va escrito. */
    private record Saved(UUID id, UUID who, String key, long amount, State state, boolean pocket, boolean cancelled, List<Step> steps,
                         long[] done, Map<String, Long> want, long at, Map<UUID, Out> outs) {}

    private final UUID id;
    private final UUID requester;
    private final String key;
    private final long amount;
    private final long at;
    private final boolean pocket;
    private List<Step> steps;
    private long[] done;
    /** Lo que falta por reunir. */
    private final Map<String, Long> want;
    private final Map<UUID, Out> outs;
    private State state;
    private boolean cancelled;

    // Lo que no se guarda
    Why why = Why.NONE;
    /** Null si no hay más que decir que {@link #why}. */
    Spot spot;
    /** Hasta cuándo no se le vuelve a pedir el turno a una que no pudo acabar lo suyo, ni se usa una que alguien soltó. */
    private final Map<UUID, Long> refused = new HashMap<>();
    private final Map<UUID, Long> barred = new HashMap<>();
    /** Desde cuándo no trabaja cada una de las que tienen que acabar lo suyo. */
    private final Map<UUID, Long> still = new HashMap<>();
    /** Las fabricaciones que puede hacer ya. */
    double credit;
    /** Ticks hasta el siguiente intento de entregar. */
    long wait;

    private Order(Saved s) {
        this.id = s.id();
        this.requester = s.who();
        this.key = s.key();
        this.amount = s.amount();
        this.at = s.at();
        this.pocket = s.pocket();
        this.steps = List.copyOf(s.steps());
        this.done = s.done().clone();
        this.want = new HashMap<>(s.want());
        this.outs = new LinkedHashMap<>(s.outs() == null ? Map.of() : s.outs());
        this.state = s.state();
        this.cancelled = s.cancelled();
        if (done.length != steps.size() || state == null || id == null || requester == null) throw new JsonParseException("pedido incompleto");
    }

    static Order of(UUID requester, Plan plan, boolean pocket, long now) {
        return new Order(new Saved(UUID.randomUUID(), requester, plan.key(), plan.amount(), plan.spends().isEmpty() ? State.WORKING : State.GATHERING,
                pocket, false, plan.steps(), new long[plan.steps().size()], plan.spends(), now, Map.of()));
    }

    /** Lo que lleva un procesador sin un pedido que se entienda: solo queda devolverlo. */
    static Order leftover(UUID owner) {
        return new Order(new Saved(UUID.randomUUID(), owner, "", 0, State.DELIVERING, false, true, List.of(), new long[0], Map.of(), 0, Map.of()));
    }

    /** Null si no se entiende. */
    static Order read(String json) {
        try {
            Saved s = GSON.fromJson(json, Saved.class);
            return s == null ? null : new Order(s);
        } catch (RuntimeException e) { // tocado a mano, o de otra versión: lo de dentro no se pierde
            return null;
        }
    }

    public String write() { return GSON.toJson(new Saved(id, requester, key, amount, state, pocket, cancelled, steps, done, want, at, outs)); }

    public UUID id() { return id; }
    public UUID requester() { return requester; }
    /** Lo pedido; vacío si no se sabe. */
    public String key() { return key; }
    public long amount() { return amount; }
    /** Cuándo se pidió, en milisegundos. */
    public long at() { return at; }
    public State state() { return state; }
    public Why why() { return why; }
    public Spot spot() { return spot; }
    /** Si lo hecho va al inventario de quien lo pidió. */
    public boolean pocket() { return pocket; }
    public boolean cancelled() { return cancelled; }
    public List<Step> steps() { return steps; }
    public long done(int step) { return done[step]; }
    public long left(int step) { return steps.get(step).times() - done[step]; }
    /** Lo que falta por reunir. */
    public Map<String, Long> want() { return Map.copyOf(want); }

    /** Las máquinas que trabajan para él. */
    public Map<UUID, Out> outs() { return new LinkedHashMap<>(outs); }

    /** Lo que las máquinas tienen de ese paso. */
    long busy(int step) { return outs.values().stream().filter(x -> x.step() == step).mapToLong(Out::n).sum(); }

    void out(UUID machine, Out x) { outs.put(machine, x); }

    void back(UUID machine) {
        outs.remove(machine);
        still.remove(machine);
    }

    /** Si queda por repartir algún paso de esa clase de máquina. */
    boolean wanted(String station, Ways ways) {
        for (int i = 0; i < steps.size(); i++) {
            if (left(i) > busy(i) && ways.byId(steps.get(i).way()).filter(w -> w.kind() == Way.Kind.MACHINE && w.station().equals(station)).isPresent()) return true;
        }
        return false;
    }

    void refuse(UUID machine, long until) { refused.put(machine, until); }
    boolean refused(UUID machine, long now) { return refused.getOrDefault(machine, 0L) > now; }
    /** Cuánto lleva sin trabajar una de la que se espera que acabe lo suyo. */
    long still(UUID machine, boolean works, long now) {
        if (!works) return now - still.computeIfAbsent(machine, k -> now);
        still.remove(machine);
        return 0;
    }

    void bar(UUID machine, long until) { barred.put(machine, until); }
    boolean barred(UUID machine, long now) { return barred.getOrDefault(machine, 0L) > now; }

    /** Cuánto va hecho, de 0 a 1, contando cada fabricación igual. */
    public double progress() {
        double all = 0;
        double made = 0;
        for (int i = 0; i < done.length; i++) {
            all += steps.get(i).times();
            made += done[i];
        }
        return state == State.DELIVERING ? 1 : all == 0 ? 0 : made / all;
    }

    void made(int step, long n) { done[step] += n; }

    /** Lo que falta se hace con otro plan, gastando lo que ya lleva. Sin máquinas suyas. */
    void renew(Plan plan) {
        steps = plan.steps();
        done = new long[steps.size()];
        want.clear();
        want.putAll(plan.spends());
        refused.clear();
        state(want.isEmpty() ? State.WORKING : State.GATHERING);
    }

    /** Llegó eso. */
    void got(String k, long n) { want.computeIfPresent(k, (x, left) -> left <= n ? null : left - n); }

    void state(State s) {
        state = s;
        why = Why.NONE;
        spot = null;
        wait = 0;
    }

    void cancel() {
        cancelled = true;
        want.clear();
        state(State.DELIVERING);
    }
}
