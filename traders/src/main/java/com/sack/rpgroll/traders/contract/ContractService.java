package com.sack.rpgroll.traders.contract;

import com.sack.rpgroll.traders.contract.BoardOffers.Offer;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.storage.ContractRow;
import com.sack.rpgroll.traders.storage.ContractState;
import com.sack.rpgroll.traders.storage.RerollRow;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.trade.Exchange;
import com.sack.rpgroll.traders.trade.TradeOutcome;
import com.sack.rpgroll.traders.util.Periods;
import org.bukkit.inventory.ItemStack;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los contratos de cada jugador: aceptar, entregar, cobrar, vencer y abandonar. Las misiones de Quests solo cuentan el
 * progreso; los plazos y los pagos son de aquí. Solo en el hilo principal.
 * <p>
 * shortcut: todas las filas en memoria, como la reputación; cargar por jugador si la tabla llega a pesar.
 */
public final class ContractService {

    /** Con esto delante se apunta un tablero donde el diario lleva el comerciante. */
    public static final String JOURNAL_PREFIX = "board:";

    /** Lo que se apunta en vez del encargo al volver a sortear. Ningún encargo se llama así: todos llevan un _. */
    public static final String REROLL = "reroll";

    private static final Logger LOG = Logger.getLogger("RPGRoll-Traders");

    /**
     * BUSY: ya tiene otro de la misma plantilla. DONE: ya lo tuvo en este periodo, acabara como acabara.
     * UNAVAILABLE: el servidor no puede pagarlo (sin economía, o un ítem que no existe).
     */
    public enum Status { AVAILABLE, ACTIVE, BUSY, DONE, COOLDOWN, LOCKED, UNAVAILABLE }

    /** Un nivel que le falta con alguien; {@code target} null = le falta un permiso. */
    public record Need(Target target, String level) {
    }

    /** @param readyAt cuándo podrá aceptarlo, con COOLDOWN; si no, null */
    public record BoardOffer(Offer offer, Status status, List<Need> missing, Instant readyAt) {
    }

    /** @param progress en las entregas, cuántos lleva encima */
    public record Active(ContractDef contract, ContractRow row, int progress) {
    }

    /**
     * Un contrato que se cerró.
     *
     * @param contract null = ya no está en contracts.yml
     * @param mailed   parte de la recompensa, o toda, está en el buzón
     */
    public record Notice(ContractRow row, ContractDef contract, boolean mailed) {
    }

    private final TradeStore store;
    private final Clock clock;
    private final Periods periods;
    private final BoardOffers offers;
    private final Supplier<ContractSettings> settings;
    private final ReputationService reputation;
    private final BiPredicate<UUID, String> permission;
    private final Exchange exchange;
    private final ItemFactory items;
    private final Supplier<CurrencyAdapter> currency;
    private final Function<UUID, TradeInventory> inventories;
    private final Consumer<Notice> notices;
    /** Concurrente solo porque PlaceholderAPI puede leerlo desde otro hilo ({@link #activeCount}). */
    private final Map<UUID, Map<String, ContractRow>> rows = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, RerollRow>> rerolls = new HashMap<>();
    /** Los conectados cuyas misiones ya se compararon con sus contratos. */
    private final Set<UUID> here = new HashSet<>();
    private ContractQuests quests = ContractQuests.NONE;
    private boolean cooking;

    /** @param inventories el inventario de un jugador conectado */
    public ContractService(TradeStore store, Clock clock, ZoneId zone, Supplier<ContractSettings> settings,
                           ReputationService reputation, BiPredicate<UUID, String> permission, Exchange exchange,
                           ItemFactory items, Supplier<CurrencyAdapter> currency,
                           Function<UUID, TradeInventory> inventories, Consumer<Notice> notices) {
        this.store = store;
        this.clock = clock;
        this.periods = new Periods(clock, zone);
        this.offers = new BoardOffers(periods);
        this.settings = settings;
        this.reputation = reputation;
        this.permission = permission;
        this.exchange = exchange;
        this.items = items;
        this.currency = currency;
        this.inventories = inventories;
        this.notices = notices;
    }

    public void load() {
        rows.clear();
        rerolls.clear();
        store.allContracts().forEach(r -> of(r.player()).put(r.contract(), r));
        store.allRerolls().forEach(r -> rerolls.computeIfAbsent(r.player(), p -> new HashMap<>()).put(r.board(), r));
    }

    /** Si están los platos y cultivos de RPGRoll-Cooking: sin ellos, los encargos que los piden no salen. */
    public void cooking(boolean on) {
        cooking = on;
    }

    private boolean usable(ContractDef c) {
        return (c.delivery() || quests.available()) && (cooking || !c.needsCooking());
    }

    /** Con Quests ya arrancado y los contratos ya publicados. */
    public void link(ContractQuests quests) {
        this.quests = quests;
    }

    /** Cada vez que cambien los ajustes. */
    public void publish() {
        quests.publish(settings.get().contracts());
    }

    /** Los ajustes de ahora: cambian con el reload. */
    public ContractSettings settings() {
        return settings.get();
    }

    private Map<String, ContractRow> of(UUID player) {
        return rows.computeIfAbsent(player, p -> new ConcurrentHashMap<>());
    }

    private List<ContractRow> activeRows(UUID player) {
        return of(player).values().stream().filter(r -> r.state() == ContractState.ACTIVE).toList();
    }

    private Optional<ContractRow> activeRow(UUID player, String contract) {
        return Optional.ofNullable(of(player).get(contract)).filter(r -> r.state() == ContractState.ACTIVE);
    }

    private void save(ContractRow row) {
        of(row.player()).put(row.contract(), row);
        store.saveContract(row);
    }

    // ---- el tablero

    public List<BoardOffer> board(UUID player, BoardDef board) {
        settle(player);
        return offers.offers(board, settings.get(), player, rerollsToday(player, board),
                this::usable).stream().map(o -> look(player, o)).toList();
    }

    private BoardOffer look(UUID player, Offer offer) {
        ContractDef contract = offer.contract();
        List<Need> missing = missing(player, contract);
        Instant readyAt = null;
        ContractRow last = of(player).get(contract.id());
        Status status;
        if (last != null && last.state() == ContractState.ACTIVE) {
            status = Status.ACTIVE;
        } else if (last != null && last.state() != ContractState.CANCELLED
                && last.acceptedAt() >= offer.since().toEpochMilli()) {
            status = Status.DONE;
        } else if (sameTemplate(player, contract).stream().anyMatch(r -> r.state() == ContractState.ACTIVE)) {
            status = Status.BUSY;
        } else if ((readyAt = readyAt(player, contract)) != null) {
            status = Status.COOLDOWN;
        } else if (!payable(contract)) {
            status = Status.UNAVAILABLE;
        } else {
            status = missing.isEmpty() ? Status.AVAILABLE : Status.LOCKED;
        }
        return new BoardOffer(offer, status, missing, readyAt);
    }

    private List<ContractRow> sameTemplate(UUID player, ContractDef contract) {
        return of(player).values().stream().filter(r -> settings.get().contract(r.contract())
                .filter(c -> c.template().equals(contract.template())).isPresent()).toList();
    }

    /** Cuándo acaba la espera desde que cerró el último de esa plantilla; null si no hay que esperar. */
    private Instant readyAt(UUID player, ContractDef contract) {
        if (contract.cooldown() == null) {
            return null;
        }
        return sameTemplate(player, contract).stream().filter(r -> r.state() != ContractState.CANCELLED)
                .map(r -> Instant.ofEpochMilli(r.closedAt()).plus(contract.cooldown()))
                .filter(clock.instant()::isBefore).max(Comparator.naturalOrder()).orElse(null);
    }

    private List<Need> missing(UUID player, ContractDef contract) {
        List<Need> out = new ArrayList<>();
        contract.levels().forEach((id, level) -> {
            // Con alguien que no existe, el nivel le falta a todos.
            Target target = reputation.target(id).orElse(Target.trader(id));
            if (!reputation.atLeast(player, target, level)) {
                out.add(new Need(target, level));
            }
        });
        if (contract.permission() != null && !permission.test(player, contract.permission())) {
            out.add(new Need(null, null));
        }
        return out;
    }

    private boolean payable(ContractDef contract) {
        Reward reward = contract.reward();
        return (reward.money() == 0 || currency.get().available())
                && reward.items().stream().allMatch(i -> items.create(i.ref(), 1).isPresent());
    }

    public ContractOutcome accept(UUID player, BoardDef board, String contract) {
        if (!store.available()) {
            return ContractOutcome.STORAGE_UNAVAILABLE;
        }
        BoardOffer offer = board(player, board).stream().filter(o -> o.offer().contract().id().equals(contract))
                .findFirst().orElse(null);
        if (offer == null) {
            return ContractOutcome.NOT_OFFERED;
        }
        switch (offer.status()) {
            case ACTIVE, BUSY, DONE -> {
                return ContractOutcome.ALREADY;
            }
            case COOLDOWN -> {
                return ContractOutcome.COOLDOWN;
            }
            case UNAVAILABLE -> {
                return ContractOutcome.UNAVAILABLE;
            }
            case LOCKED -> {
                return ContractOutcome.LOCKED;
            }
            case AVAILABLE -> {
            }
        }
        if (activeRows(player).size() >= settings.get().maxActive()) {
            return ContractOutcome.TOO_MANY;
        }
        ContractDef def = offer.offer().contract();
        if (!def.delivery()) {
            if (quests.alreadyThere(player, def)) {
                return ContractOutcome.ALREADY_THERE;
            }
            quests.start(player, def);
        }
        long now = clock.millis();
        save(new ContractRow(player, contract, board.id(), ContractState.ACTIVE, now, now + def.duration().toMillis(), 0));
        return ContractOutcome.SUCCESS;
    }

    // ---- volver a sortear

    private int rerollsToday(UUID player, BoardDef board) {
        RerollRow row = rerolls.getOrDefault(player, Map.of()).get(board.id());
        return row == null || row.day() != periods.day() ? 0 : row.count();
    }

    public int rerollsLeft(UUID player, BoardDef board) {
        return Math.max(0, settings.get().rerollsPerDay() - rerollsToday(player, board));
    }

    public ContractOutcome reroll(UUID player, BoardDef board) {
        if (!store.available()) {
            return ContractOutcome.STORAGE_UNAVAILABLE;
        }
        if (rerollsLeft(player, board) == 0) {
            return ContractOutcome.NO_REROLLS;
        }
        RerollRow row = new RerollRow(player, board.id(), periods.day(), rerollsToday(player, board) + 1);
        Runnable done = () -> {
            rerolls.computeIfAbsent(player, p -> new HashMap<>()).put(board.id(), row);
            store.saveReroll(row);
        };
        double price = settings.get().rerollPrice();
        if (price == 0) {
            done.run();
            return ContractOutcome.SUCCESS;
        }
        String id = settings.get().rerollCurrency();
        CurrencyResult funds = currency.get().check(player, id, price);
        if (funds != CurrencyResult.SUCCESS) {
            return funds == CurrencyResult.INSUFFICIENT_FUNDS
                    ? ContractOutcome.INSUFFICIENT_FUNDS : ContractOutcome.UNAVAILABLE;
        }
        return outcome(exchange.run(new Exchange.Deal(player, JOURNAL_PREFIX + board.id(), REROLL, Map.of(), List.of(), id,
                price), inventories.apply(player), done));
    }

    private static ContractOutcome outcome(TradeOutcome o) {
        return switch (o) {
            case SUCCESS, MAILED -> ContractOutcome.SUCCESS;
            case INSUFFICIENT_FUNDS -> ContractOutcome.INSUFFICIENT_FUNDS;
            default -> ContractOutcome.UNAVAILABLE;
        };
    }

    // ---- cumplir

    /** Cuántos tiene, sin cerrar los vencidos ni tocar nada más: vale desde cualquier hilo. */
    public int activeCount(UUID player) {
        return (int) rows.getOrDefault(player, Map.of()).values().stream()
                .filter(r -> r.state() == ContractState.ACTIVE).count();
    }

    public List<Active> active(UUID player) {
        settle(player);
        return activeRows(player).stream().sorted(Comparator.comparingLong(ContractRow::acceptedAt)
                        .thenComparing(ContractRow::contract))
                .flatMap(r -> settings.get().contract(r.contract()).map(c -> new Active(c, r, progress(c, r))).stream())
                .toList();
    }

    private int progress(ContractDef contract, ContractRow row) {
        int n = contract.delivery() ? inventories.apply(row.player()).count(contract.goal().item())
                : quests.progress(row.player(), contract.questId()).orElse(0);
        return Math.min(n, contract.goal().amount());
    }

    public ContractOutcome deliver(UUID player, String board, String contract) {
        if (!store.available()) {
            return ContractOutcome.STORAGE_UNAVAILABLE;
        }
        ContractRow row = activeRow(player, contract).orElse(null);
        ContractDef def = settings.get().contract(contract).filter(ContractDef::delivery).orElse(null);
        if (row == null || def == null) {
            return ContractOutcome.NOT_OFFERED;
        }
        if (!row.board().equals(board)) {
            return ContractOutcome.WRONG_BOARD;
        }
        TradeInventory inv = inventories.apply(player);
        ItemRef item = def.goal().item();
        int amount = def.goal().amount();
        if (inv.count(item) < amount) {
            return ContractOutcome.MISSING_ITEMS;
        }
        if (!payable(def)) {
            return ContractOutcome.UNAVAILABLE;
        }
        List<ItemStack> results = results(def);
        if (!inv.canFit(results, List.of(new ItemStackDef(item, amount)))) {
            return ContractOutcome.NO_SPACE;
        }
        TradeOutcome paid = exchange.run(deal(row, def, Map.of(item, amount), results), inv,
                () -> save(row.closed(ContractState.DONE, clock.millis())));
        ContractOutcome outcome = outcome(paid);
        if (outcome == ContractOutcome.SUCCESS) {
            finish(row, def, paid == TradeOutcome.MAILED);
        }
        return outcome;
    }

    /** Quests completó esa misión. Puede no ser de un contrato, o ser de uno que ya se cerró. */
    public void completed(UUID player, String questId) {
        if (!questId.startsWith(ContractDef.QUEST_PREFIX)) {
            return;
        }
        String id = questId.substring(ContractDef.QUEST_PREFIX.length());
        ContractRow row = activeRow(player, id).orElse(null);
        ContractDef def = settings.get().contract(id).filter(c -> !c.delivery()).orElse(null);
        if (row == null || def == null) {
            return;
        }
        // Antes de pagar: si algo falla a partir de aquí, nunca se paga dos veces.
        save(row.closed(ContractState.DONE, clock.millis()));
        boolean mailed = exchange.pay(deal(row, def, Map.of(), results(def)), inventories.apply(player), def.name());
        finish(row, def, mailed);
    }

    private static Exchange.Deal deal(ContractRow row, ContractDef def, Map<ItemRef, Integer> costs,
                                      List<ItemStack> results) {
        return new Exchange.Deal(row.player(), JOURNAL_PREFIX + row.board(), def.id(), costs, results, def.reward().currency(),
                -def.reward().money());
    }

    /** Uno que ya no se pueda crear (se quitó su plugin) se queda sin dar, y se dice en la consola. */
    private List<ItemStack> results(ContractDef def) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStackDef i : def.reward().items()) {
            items.stacks(i.ref(), i.amount()).ifPresentOrElse(out::addAll, () -> LOG.warning("✘ Contrato " + def.id()
                    + ": no se pudo dar " + i.amount() + " × " + i.ref() + ", que no existe."));
        }
        return out;
    }

    private void finish(ContractRow row, ContractDef def, boolean mailed) {
        reward(row.player(), def, def.reward().reputation());
        notices.accept(new Notice(of(row.player()).get(row.contract()), def, mailed));
    }

    /** Lo pagado ya está pagado: si esto falla, se apunta y ya. */
    private void reward(UUID player, ContractDef def, Map<String, Double> points) {
        try {
            points.forEach((id, n) -> reputation.target(id).ifPresent(t -> reputation.grant(player, t, n)));
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo apuntar la reputación del contrato " + def.id(), e);
        }
    }

    // ---- cerrar

    /** Lo que se pierde al fallar o abandonar este contrato, en negativo. */
    public Map<String, Double> penalty(ContractDef contract) {
        Map<String, Double> out = new HashMap<>();
        contract.reward().reputation().forEach((id, points) -> {
            if (points > 0 && settings.get().failureShare() > 0) {
                out.put(id, -settings.get().failureShare() * points);
            }
        });
        return out;
    }

    public ContractOutcome abandon(UUID player, String contract) {
        ContractRow row = activeRow(player, contract).orElse(null);
        if (row == null) {
            return ContractOutcome.NOT_OFFERED;
        }
        close(row, ContractState.ABANDONED);
        return ContractOutcome.SUCCESS;
    }

    private void close(ContractRow row, ContractState state) {
        ContractRow closed = row.closed(state, clock.millis());
        save(closed);
        ContractDef def = settings.get().contract(row.contract()).orElse(null);
        if (def == null || !def.delivery()) {
            quests.drop(row.player(), ContractDef.QUEST_PREFIX + row.contract());
        }
        if (def != null && state != ContractState.CANCELLED) {
            reward(row.player(), def, penalty(def));
        }
        notices.accept(new Notice(closed, def, false));
    }

    /** Compara sus contratos con sus misiones, una vez por sesión, y cierra lo que toque. */
    public void joined(UUID player) {
        settle(player);
    }

    public void left(UUID player) {
        here.remove(player);
    }

    /** Cada minuto. */
    public void tick() {
        List.copyOf(here).forEach(this::sweep);
    }

    private void settle(UUID player) {
        if (here.add(player) && quests.available()) {
            reconcile(player);
        }
        sweep(player);
    }

    /**
     * Quests guarda al salir, al empezar un contrato y al completar, no en cada avance: tras un corte puede haber
     * olvidado una misión o ir por delante de nuestras filas. Nada de eso es culpa del jugador.
     */
    private void reconcile(UUID player) {
        for (ContractRow row : activeRows(player)) {
            ContractDef def = settings.get().contract(row.contract()).filter(c -> !c.delivery()).orElse(null);
            if (def == null || quests.progress(player, def.questId()).isPresent()) {
                continue;
            }
            if (quests.completedAt(player, def.questId()).orElse(0) >= row.acceptedAt()) {
                save(row.closed(ContractState.DONE, clock.millis())); // se pagó al completarla
            } else {
                quests.start(player, def);
            }
        }
        for (String quest : quests.active(player)) {
            if (activeRow(player, quest.substring(ContractDef.QUEST_PREFIX.length())).isEmpty()) {
                quests.drop(player, quest);
            }
        }
    }

    private void sweep(UUID player) {
        for (ContractRow row : activeRows(player)) {
            ContractDef def = settings.get().contract(row.contract()).orElse(null);
            boolean impossible = def != null && !def.delivery() && !quests.available();
            if (def == null) {
                close(row, ContractState.CANCELLED);
            } else if (clock.millis() >= row.deadline()) {
                close(row, impossible ? ContractState.CANCELLED : ContractState.FAILED);
            } else if (!def.delivery() && !impossible && quests.progress(player, def.questId()).isEmpty()) {
                close(row, ContractState.ABANDONED); // con /quest abandon
            }
        }
    }
}
