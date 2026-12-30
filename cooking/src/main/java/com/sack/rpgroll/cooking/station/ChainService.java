package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.CookPlan;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * «Preparar todo»: aparta lo crudo, manda cada tanda a una estación libre y recoge lo que sale para la siguiente. El pedido vive en
 * una despensa y se guarda con ella; mientras su chunk no está cargado, espera.
 */
public final class ChainService implements StationEnv.Deliveries {

    /** Cada cuántos ticks se llama a {@link #tick()}. */
    public static final int PERIOD = 20;
    /** Pedidos a la vez en una despensa. */
    public static final int MAX_CHAINS = 9;
    /** Tandas de un pedido, contando las de todos sus pasos. */
    public static final int MAX_STEPS = 256;
    /** Las que un pedido deja esperando en una estación: el resto de la cola es para los demás. */
    private static final int AHEAD = 2;
    private static final ItemRef EMPTY_BUCKET = new ItemRef(ItemRef.VANILLA, "bucket");
    private static final ItemRef MILK_BUCKET = new ItemRef(ItemRef.VANILLA, "milk_bucket");

    public enum Result { OK, NO_PANTRY, NOT_ENOUGH, NO_STATION, NOT_KNOWN, FULL, TOO_LONG }

    /** Cómo acabó un pedido, para contárselo a quien lo hizo. */
    public enum End { DONE, BROKEN }

    /** Lo que pasa con los pedidos cuando nadie los está mirando. */
    public interface Listener {
        void ended(Chain<ItemStack> chain, End end);
    }

    /**
     * Lo que haría falta para un pedido.
     *
     * @param absent    las estaciones que la cocina no tiene
     * @param utensils  los utensilios que no están en ninguna estación ni en las despensas
     * @param unknown   las recetas que ese jugador aún no sabe
     */
    public record Plan(CookPlan plan, Set<StationKind> absent, Set<String> utensils, Set<String> unknown) {
    }

    /**
     * Cómo va una receta de un pedido.
     *
     * @param done    tandas acabadas
     * @param cooking las que están en alguna estación
     * @param lacks   lo que la tiene parada, o null
     */
    public record Progress(String recipe, int done, int cooking, int total, StationLogic.Wait lacks) {
    }

    private final StationService service;
    private final StationRepository repository;
    private final Cooks cooks;
    private final Listener listener;

    public ChainService(StationService service, StationRepository repository, Cooks cooks, Listener listener) {
        this.service = service;
        this.repository = repository;
        this.cooks = cooks;
        this.listener = listener;
        service.deliveries(this);
    }

    // ---- encargar

    /** Las despensas que puede usar desde esa estación, la más cercana primero. */
    public List<Station> pantries(Player player, Station at) {
        return service.kitchen(player, at).stream().filter(s -> s.state().kind() == StationKind.PANTRY).toList();
    }

    public Plan plan(Player player, Station at, Recipe dish, int batches) {
        return plan(player, service.kitchen(player, at), service.larder(player, at).count(), dish, batches);
    }

    private Plan plan(Player player, List<Station> kitchen, Map<ItemRef, Integer> have, Recipe dish, int batches) {
        CookPlan plan = CookPlan.of(service.kitchen().content(), dish.output(), batches * dish.amount(), have);
        Set<StationKind> absent = new HashSet<>();
        Set<String> utensils = new HashSet<>();
        Set<String> unknown = new HashSet<>();
        for (CookPlan.Step step : plan.steps()) {
            Recipe r = step.recipe();
            if (kitchen.stream().noneMatch(s -> s.state().kind() == r.station())) {
                absent.add(r.station());
            } else if (r.utensil() != null && kitchen.stream().noneMatch(s -> isUtensil(s.state().utensil(), r.utensil())
                    || s.state().kind() == StationKind.PANTRY && s.state().outputs().stream().anyMatch(i -> isUtensil(i, r.utensil())))) {
                utensils.add(r.utensil());
            }
            if (!cooks.knows(player, r)) {
                unknown.add(r.id());
            }
        }
        return new Plan(plan, absent, utensils, unknown);
    }

    /** Lo que esa cocina puede hacer entero ahora mismo. */
    public List<Recipe> possible(Player player, Station at) {
        List<Station> kitchen = service.kitchen(player, at);
        Map<ItemRef, Integer> have = service.larder(player, at).count();
        return service.kitchen().content().recipes().stream().filter(r -> {
            Plan plan = plan(player, kitchen, have, r, 1);
            return plan.plan().missing().isEmpty() && plan.absent().isEmpty() && plan.unknown().isEmpty();
        }).toList();
    }

    /** Aparta los ingredientes de su mochila y de la cocina, y empieza. */
    public Result start(Player player, Station at, Recipe dish, int batches) {
        return start(player, at, dish, batches, new Larder.Held());
    }

    private Result start(Player player, Station at, Recipe dish, int batches, Larder.Held held) {
        if (!service.allowed(player, at) || service.kitchen().content().recipe(dish.id()).filter(dish::equals).isEmpty()) {
            return Result.NO_PANTRY;
        }
        List<Station> kitchen = service.kitchen(player, at);
        List<Station> pantries = kitchen.stream().filter(s -> s.state().kind() == StationKind.PANTRY).toList();
        if (pantries.isEmpty()) {
            return Result.NO_PANTRY;
        }
        Station pantry = pantries.stream().filter(s -> s.state().chains().size() < MAX_CHAINS).findFirst().orElse(null);
        Larder larder = service.larder(player, at, held);
        Plan plan = plan(player, kitchen, larder.count(), dish, batches);
        Result result = pantry == null ? Result.FULL : !plan.plan().missing().isEmpty() ? Result.NOT_ENOUGH
                : !plan.absent().isEmpty() ? Result.NO_STATION : !plan.unknown().isEmpty() ? Result.NOT_KNOWN
                : plan.plan().steps().stream().mapToInt(CookPlan.Step::batches).sum() > MAX_STEPS ? Result.TOO_LONG : Result.OK;
        if (result != Result.OK) {
            held.giveBack(player);
            return result;
        }
        List<Chain.Step> steps = plan.plan().steps().stream().map(step -> new Chain.Step(step.recipe().id(),
                cooks.hand(player, step.recipe()), step.batches(), step.uses())).toList();
        List<Chain.Spot> spots = kitchen.stream().map(s -> new Chain.Spot(s.block().getX(), s.block().getY(), s.block().getZ())).toList();
        List<ItemStack> pool = larder.take(List.of(plan.plan().taken())).getFirst();
        if (!larder.commit()) {
            return start(player, at, dish, batches, held);
        }
        held.giveBack(player);
        Chain<ItemStack> chain = new Chain<>(UUID.randomUUID(), player.getUniqueId(), dish.id(), batches, steps, spots, pool, false);
        pantry.state().add(chain);
        advance(pantry, chain);
        service.touched(pantry);
        return Result.OK;
    }

    /**
     * Deja de repartir y devuelve a la despensa lo que no se gastó; lo que no cabe va a la mochila. Una tanda en marcha acaba en su
     * estación. Lo cancela quien lo pidió o el dueño de la despensa.
     */
    public boolean cancel(Player player, Station pantry, UUID id) {
        Chain<ItemStack> chain = find(pantry, id).orElse(null);
        if (chain == null || !service.allowed(player, pantry) || !chain.by().equals(player.getUniqueId()) && !service.owns(player, pantry)) {
            return false;
        }
        close(pantry, chain);
        List<ItemStack> pool = chain.items();
        for (int i = pool.size() - 1; i >= 0; i--) {
            ItemStack rest = player.getInventory().addItem(pool.get(i)).values().stream().findFirst().orElse(null);
            if (rest == null) {
                pool.remove(i);
            } else {
                pool.set(i, rest);
            }
        }
        if (pool.isEmpty()) {
            pantry.state().remove(chain);
        }
        service.touched(pantry);
        return true;
    }

    /** Recoge las tandas que aún no empezaron y vacía lo que quepa. */
    private void close(Station pantry, Chain<ItemStack> chain) {
        for (Station station : spots(pantry, chain)) {
            List<Order<ItemStack>> queue = station.state().queue();
            boolean any = false;
            for (int i = queue.size() - 1; i >= 0; i--) {
                Order<ItemStack> order = queue.get(i);
                if (order.ticket() != null && order.ticket().chain().equals(chain.id())) {
                    order.items().forEach(item -> pour(chain, item));
                    station.state().order(i, null);
                    any = true;
                }
            }
            if (any) {
                service.touched(station);
            }
        }
        chain.close();
        empty(pantry, chain);
    }

    // ---- repartir

    public void tick() {
        service.each(repository.loaded().stream().filter(s -> !s.locked() && !s.state().chains().isEmpty()).toList(), pantry -> {
            boolean changed = false;
            for (Chain<ItemStack> chain : List.copyOf(pantry.state().chains())) {
                changed |= advance(pantry, chain);
            }
            if (changed) {
                service.touched(pantry);
            }
        });
    }

    private static Optional<Chain<ItemStack>> find(Station pantry, UUID id) {
        return pantry.state().chains().stream().filter(c -> c.id().equals(id)).findFirst();
    }

    /** Las estaciones de ese pedido que siguen en su sitio. */
    private List<Station> spots(Station pantry, Chain<ItemStack> chain) {
        World world = pantry.block().getWorld();
        return chain.spots().stream().filter(s -> repository.knows(world, s.x(), s.z()))
                .map(s -> repository.get(world.getBlockAt(s.x(), s.y(), s.z())).orElse(null))
                .filter(s -> s != null && !s.locked()).toList();
    }

    private boolean loaded(Station pantry, Chain<ItemStack> chain) {
        return chain.spots().stream().allMatch(s -> repository.knows(pantry.block().getWorld(), s.x(), s.z()));
    }

    private boolean advance(Station pantry, Chain<ItemStack> chain) {
        if (chain.closing()) {
            return finish(pantry, chain, null);
        }
        List<Station> kitchen = spots(pantry, chain);
        if (broken(chain)) {
            close(pantry, chain);
            finish(pantry, chain, End.BROKEN);
            return true;
        }
        boolean changed = false;
        boolean possible = false;
        for (Chain.Step step : chain.steps()) {
            Recipe recipe = service.kitchen().content().recipe(step.recipe()).orElse(null);
            while (recipe != null && !step.left().isEmpty() && holds(chain, step.left().getFirst())) {
                possible = true;
                Station free = free(kitchen, recipe).orElse(null);
                if (free == null) {
                    break;
                }
                List<ItemStack> batch = draw(chain, chain.send(step));
                Block home = pantry.block();
                free.state().add(new Order<>(recipe.id(), chain.by(), step.hand(), List.of(batch),
                        new Ticket(chain.id(), home.getX(), home.getY(), home.getZ())));
                service.touched(free);
                changed = true;
            }
        }
        for (Station station : kitchen) {
            if (serves(station, chain) && supply(kitchen, station)) {
                service.touched(station);
                changed = true;
            }
        }
        if (changed || !loaded(pantry, chain) || kitchen.stream().anyMatch(s -> serves(s, chain))) {
            return changed;
        }
        if (chain.steps().stream().allMatch(step -> step.left().isEmpty())) {
            chain.close();
            return finish(pantry, chain, End.DONE);
        }
        if (!possible) { // algo se perdió por el camino, como un chunk que volvió atrás tras un corte
            close(pantry, chain);
            return finish(pantry, chain, End.BROKEN);
        }
        return false;
    }

    /** Una receta que ya no existe o que ahora cuesta otra cosa. */
    private boolean broken(Chain<ItemStack> chain) {
        return chain.steps().stream().filter(step -> !step.left().isEmpty()).anyMatch(step -> service.kitchen().content().recipe(step.recipe())
                .filter(r -> CookPlan.pays(r, step.left().getFirst())).isEmpty());
    }

    /** Lo deja en la despensa y, cuando no le queda nada, lo quita. */
    private boolean finish(Station pantry, Chain<ItemStack> chain, End end) {
        if (end != null) {
            listener.ended(chain, end);
        }
        boolean moved = empty(pantry, chain);
        if (chain.items().isEmpty()) {
            pantry.state().remove(chain);
            return true;
        }
        return moved || end != null;
    }

    private boolean empty(Station pantry, Chain<ItemStack> chain) {
        List<ItemStack> pool = chain.items();
        boolean moved = false;
        for (int i = pool.size() - 1; i >= 0; i--) {
            ItemStack item = pool.get(i);
            ItemStack rest = StationLogic.put(pantry.state(), item, service.env(pantry));
            if (rest == null) {
                pool.remove(i);
                moved = true;
            } else if (rest.getAmount() < item.getAmount()) {
                pool.set(i, rest);
                moved = true;
            }
        }
        return moved;
    }

    private ItemMatcher matcher() {
        return service.kitchen().matcher();
    }

    private boolean holds(Chain<ItemStack> chain, Map<ItemRef, Integer> batch) {
        Map<ItemRef, Integer> has = new HashMap<>();
        chain.items().forEach(item -> matcher().paid(item).ifPresent(ref -> has.merge(ref, item.getAmount(), Integer::sum)));
        return batch.entrySet().stream().allMatch(e -> has.getOrDefault(e.getKey(), 0) >= e.getValue());
    }

    private List<ItemStack> draw(Chain<ItemStack> chain, Map<ItemRef, Integer> batch) {
        List<ItemStack> out = new ArrayList<>();
        List<ItemStack> pool = chain.items();
        batch.forEach((ref, amount) -> {
            int left = amount;
            for (int i = 0; i < pool.size() && left > 0; i++) {
                ItemStack item = pool.get(i);
                if (matcher().paid(item).filter(ref::equals).isEmpty()) {
                    continue;
                }
                int n = Math.min(left, item.getAmount());
                out.add(Larder.copy(item, n));
                pool.set(i, n == item.getAmount() ? null : Larder.copy(item, item.getAmount() - n));
                left -= n;
            }
            pool.removeIf(Objects::isNull);
        });
        return out;
    }

    /** Añade al pedido, sobre lo igual si lo hay. */
    private static void pour(Chain<ItemStack> chain, ItemStack item) {
        List<ItemStack> pool = chain.items();
        for (int i = 0; i < pool.size(); i++) {
            ItemStack there = pool.get(i);
            if (there.isSimilar(item) && there.getAmount() + item.getAmount() <= there.getMaxStackSize()) {
                pool.set(i, Larder.copy(there, there.getAmount() + item.getAmount()));
                return;
            }
        }
        pool.add(item.clone());
    }

    private static boolean serves(Station station, Chain<ItemStack> chain) {
        return cookingFor(station, chain, null) > 0;
    }

    /** Las tandas de ese pedido que tiene, de una receta o, con null, de cualquiera. */
    private static int cookingFor(Station station, Chain<ItemStack> chain, String recipe) {
        Running<ItemStack> running = station.state().running();
        Predicate<Ticket> own = ticket -> ticket != null && ticket.chain().equals(chain.id());
        return (int) station.state().queue().stream().filter(o -> own.test(o.ticket()) && (recipe == null || recipe.equals(o.recipe()))).count()
                + (running != null && own.test(running.ticket()) && (recipe == null || recipe.equals(running.recipe())) ? 1 : 0);
    }

    private boolean isUtensil(ItemStack item, String utensil) {
        return CookingItems.id(item).flatMap(service.kitchen().content()::item).map(CookItem::utensil).filter(utensil::equals).isPresent();
    }

    private boolean mounted(Station station, Recipe recipe) {
        return recipe.utensil() == null || isUtensil(station.state().utensil(), recipe.utensil());
    }

    /** La de menos trabajo que pueda con ella; si a ninguna le vale el utensilio, se lo pone de la despensa. */
    private Optional<Station> free(List<Station> kitchen, Recipe recipe) {
        List<Station> able = kitchen.stream().filter(s -> s.state().kind() == recipe.station() && s.state().queue().size() < AHEAD)
                .sorted(Comparator.comparingInt(s -> s.state().queue().size() + (s.state().running() == null ? 0 : 1))).toList();
        Optional<Station> ready = able.stream().filter(s -> mounted(s, recipe)).findFirst();
        if (ready.isPresent()) {
            return ready;
        }
        // Solo a una sin nada pendiente: quitárselo a un pedido ajeno lo dejaría parado.
        return able.stream().filter(s -> s.state().queue().isEmpty()).findFirst().filter(s -> swap(kitchen, s, recipe.utensil()));
    }

    /** De una despensa o de otra estación que no lo esté usando. */
    private boolean swap(List<Station> kitchen, Station station, String utensil) {
        Station idle = kitchen.stream().filter(s -> s != station && isUtensil(s.state().utensil(), utensil) && s.state().running() == null
                && s.state().queue().isEmpty()).findFirst().orElse(null);
        if (idle != null) {
            ItemStack before = station.state().utensil();
            station.state().utensil(idle.state().utensil());
            idle.state().utensil(before);
            service.touched(idle);
            return true;
        }
        return fromPantry(kitchen, item -> isUtensil(item, utensil), item -> {
            ItemStack before = station.state().utensil();
            station.state().utensil(Larder.copy(item, 1));
            return before;
        });
    }

    private interface Use {
        /** @return lo que se deja en su lugar, o null */
        ItemStack apply(ItemStack item);
    }

    /** Gasta uno de lo primero que valga de una despensa. */
    private boolean fromPantry(List<Station> kitchen, Predicate<ItemStack> wanted, Use use) {
        for (Station pantry : kitchen) {
            List<ItemStack> shelves = pantry.state().outputs();
            for (int i = 0; pantry.state().kind() == StationKind.PANTRY && i < shelves.size(); i++) {
                ItemStack item = shelves.get(i);
                if (item == null || !wanted.test(item)) {
                    continue;
                }
                ItemStack back = use.apply(item);
                pantry.state().output(i, item.getAmount() == 1 ? null : Larder.copy(item, item.getAmount() - 1));
                ItemStack rest = back == null ? null : StationLogic.put(pantry.state(), back, service.env(pantry));
                if (rest != null) {
                    pantry.block().getWorld().dropItemNaturally(pantry.block().getLocation().add(0.5, 1.2, 0.5), rest);
                }
                service.touched(pantry);
                return true;
            }
        }
        return false;
    }

    /** Le pone lo que le falta para seguir, si la cocina lo tiene. */
    private boolean supply(List<Station> kitchen, Station station) {
        StationState<ItemStack> state = station.state();
        StationLogic.Wait wait = service.waiting(station).orElse(null);
        if (wait == null) {
            return false;
        }
        return switch (wait) {
            case WATER -> {
                boolean sink = kitchen.stream().anyMatch(s -> s.state().kind() == StationKind.SINK);
                if (sink) {
                    state.water(Recipe.TANK);
                }
                yield sink;
            }
            case MILK -> state.milk() + StationService.BUCKET <= Recipe.TANK && fromPantry(kitchen,
                    item -> matcher().matches(item, MILK_BUCKET), item -> {
                        state.milk(state.milk() + StationService.BUCKET);
                        return service.kitchen().items().create(EMPTY_BUCKET, 1).orElse(null);
                    });
            case FUEL -> fromPantry(kitchen, this::burns, item -> {
                state.fuel(state.fuel() + service.kitchen().fuel().get(item.getType()));
                return null;
            });
            case UTENSIL -> {
                String id = state.queue().getFirst().recipe();
                String utensil = service.kitchen().content().recipe(id).map(Recipe::utensil).orElse(null);
                yield utensil != null && swap(kitchen, station, utensil);
            }
            case HEAT, SPACE -> false;
        };
    }

    private boolean burns(ItemStack item) {
        Material type = item.getType();
        return CookingItems.id(item).isEmpty() && service.kitchen().fuel().containsKey(type) && matcher().ref(item).isPresent()
                && !type.name().endsWith("_BUCKET");
    }

    // ---- lo que llega de las estaciones

    @Override
    public StationLogic.Delivery deliver(World world, Ticket ticket, List<ItemStack> made) {
        return toChain(world, ticket, (pantry, chain) -> made.forEach(item -> pour(chain, item)));
    }

    @Override
    public StationLogic.Delivery giveBack(World world, Ticket ticket, String recipe, List<ItemStack> batch) {
        return toChain(world, ticket, (pantry, chain) -> {
            Map<ItemRef, Integer> again = new HashMap<>();
            for (ItemStack item : batch) {
                matcher().paid(item).ifPresent(ref -> again.merge(ref, item.getAmount(), Integer::sum));
                pour(chain, item);
            }
            chain.again(recipe, again);
        });
    }

    private interface Into {
        void put(Station pantry, Chain<ItemStack> chain);
    }

    private StationLogic.Delivery toChain(World world, Ticket ticket, Into action) {
        if (!repository.knows(world, ticket.x(), ticket.z())) {
            return StationLogic.Delivery.LATER;
        }
        Station pantry = repository.get(world.getBlockAt(ticket.x(), ticket.y(), ticket.z())).filter(s -> !s.locked()).orElse(null);
        Chain<ItemStack> chain = pantry == null ? null : find(pantry, ticket.chain()).orElse(null);
        if (chain == null || chain.closing()) {
            return StationLogic.Delivery.NOBODY;
        }
        action.put(pantry, chain);
        pantry.state().touch();
        repository.save(pantry);
        return StationLogic.Delivery.DONE;
    }

    // ---- mirar

    /** Cómo va cada receta de ese pedido, en orden de cocina. */
    public List<Progress> progress(Station pantry, Chain<ItemStack> chain) {
        List<Station> kitchen = spots(pantry, chain);
        return chain.steps().stream().map(step -> {
            int cooking = kitchen.stream().mapToInt(s -> cookingFor(s, chain, step.recipe())).sum();
            StationLogic.Wait wait = kitchen.stream().filter(s -> cookingFor(s, chain, step.recipe()) > 0)
                    .map(s -> service.waiting(s).orElse(null)).filter(Objects::nonNull).findFirst().orElse(null);
            Recipe recipe = service.kitchen().content().recipe(step.recipe()).orElse(null);
            if (cooking == 0 && !step.left().isEmpty() && recipe != null && holds(chain, step.left().getFirst())
                    && kitchen.stream().noneMatch(s -> s.state().kind() == recipe.station() && mounted(s, recipe))) {
                wait = StationLogic.Wait.UTENSIL;
            }
            return new Progress(step.recipe(), step.total() - step.left().size() - cooking, cooking, step.total(), wait);
        }).toList();
    }
}
