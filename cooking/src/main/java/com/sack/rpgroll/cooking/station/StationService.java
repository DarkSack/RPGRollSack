package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.CookPlan;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Las estaciones del mundo. Todo lo que un jugador les hace pasa por aquí, que mueve los ítems y lo escribe en el chunk en el
 * mismo paso. Solo el hilo principal.
 */
public final class StationService {

    /** Una rejilla: no tapa la luz y tarda en romperse. El modelo va encima. */
    public static final Material CARRIER = Material.WAXED_COPPER_GRATE;
    /** Cada cuántos ticks se revisan. */
    public static final int PERIOD = 10;
    /** Lo más que avanza de golpe al volver a cargarse: dos horas. */
    static final int MAX_OFFLINE = 144_000;
    public static final int MAX_BATCHES = 16;
    private static final double REACH = 6;
    /** Bloques de una cocina, como mucho. */
    public static final int CONNECTED = 64;
    private static final String ADMIN = "rpgcooking.admin";
    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN);
    /** Medidas de un cubo; una botella es 1. */
    public static final int BUCKET = 3;
    /** Con más fuego que esto no se admite más combustible: se gastaría sin que nadie lo vea. */
    private static final int FULL_FUEL = 32_000;
    private static final ItemRef EMPTY_BUCKET = new ItemRef(ItemRef.VANILLA, "bucket");
    private static final ItemRef EMPTY_BOTTLE = new ItemRef(ItemRef.VANILLA, "glass_bottle");
    private static final ItemRef WATER_BUCKET = new ItemRef(ItemRef.VANILLA, "water_bucket");
    private static final ItemRef WATER_BOTTLE = new ItemRef(ItemRef.VANILLA, "potion");

    /** El «utensil:» del mortero portátil. */
    public static final String MORTAR = "mortar";

    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    /** Un menú abierto sobre una estación. */
    public interface Viewer {
        void changed();

        /** Ya no está: la rompieron o se descargó su chunk. */
        void gone();
    }

    private final Supplier<Kitchen> kitchen;
    private final StationRepository repository;
    private final StationDisplays displays;
    private final BiPredicate<Player, Block> canBreak;
    private final Cooks cooks;
    private final Map<Station, Map<UUID, Viewer>> viewers = new HashMap<>();
    private StationEnv.Deliveries deliveries = StationEnv.Deliveries.NONE;
    private Function<Block, Optional<ItemContainer>> containers = block -> Optional.empty();
    private Consumer<Station> removed = station -> { };
    /** Las que ya se avisó que fallan. */
    private final Set<Station> failed = Collections.newSetFromMap(new WeakHashMap<>());

    public StationService(Supplier<Kitchen> kitchen, StationRepository repository, StationDisplays displays,
            BiPredicate<Player, Block> canBreak, Cooks cooks) {
        this.kitchen = kitchen;
        this.repository = repository;
        this.displays = displays;
        this.canBreak = canBreak;
        this.cooks = cooks;
    }

    /** Dónde buscar los almacenes de otros plugins: el que ocupa un bloque. */
    public void containers(Function<Block, Optional<ItemContainer>> source) {
        containers = source;
    }

    void deliveries(StationEnv.Deliveries deliveries) {
        this.deliveries = deliveries;
    }

    /** Lo que hacer después de quitar una. */
    public void onRemoved(Consumer<Station> action) {
        removed = removed.andThen(action);
    }

    public Kitchen kitchen() {
        return kitchen.get();
    }

    /** La estación de ese bloque. Si otro la tapó (WorldEdit, /setblock), se retira aquí y suelta lo que tenía. */
    public Optional<Station> at(Block block) {
        Optional<Station> found = repository.get(block);
        if (found.isPresent() && !found.get().locked() && block.getType() != CARRIER) {
            remove(found.get(), true, false);
            return Optional.empty();
        }
        return found;
    }

    // ---- poner, romper y cargar

    /** Pone el bloque mirando a quien lo coloca. */
    public Station place(Player player, Block block, StationKind kind) {
        at(block); // si queda una de antes, suelta lo suyo
        block.setType(CARRIER);
        StationState<ItemStack> state = new StationState<>(kind, player.getUniqueId());
        state.lastTick(block.getWorld().getGameTime());
        Station station = new Station(block, state, Math.floorMod(Math.round(player.getLocation().getYaw() / 90) + 2, 4));
        repository.put(station);
        displays.show(station);
        return station;
    }

    /**
     * Quita la estación y suelta lo que tenía. Lo que se estaba cocinando vuelve en crudo: si saliera hecho, romperla sería una
     * forma de cocinar al instante.
     *
     * @param dropItself si suelta también la estación
     * @return false si ya no estaba o está bloqueada
     */
    public boolean breakAt(Station station, boolean dropItself) {
        return remove(station, dropItself, true);
    }

    private boolean remove(Station station, boolean dropItself, boolean clearBlock) {
        if (station.locked() || repository.get(station.block()).orElse(null) != station) {
            return false;
        }
        repository.remove(station);
        displays.remove(station);
        if (clearBlock) {
            station.block().setType(Material.AIR);
        }
        StationState<ItemStack> state = station.state();
        List<ItemStack> drops = new ArrayList<>(state.outputs());
        if (state.kind() == StationKind.FRIDGE) {
            drops.replaceAll(item -> item == null ? null : kitchen().items().chilled(item));
        }
        drops.add(state.utensil());
        Running<ItemStack> running = state.running();
        StationEnv env = env(station);
        if (running != null) {
            boolean done = running.done() >= running.total();
            List<ItemStack> left = done ? running.outputs() : running.spent();
            boolean kept = running.ticket() != null && StationLogic.Delivery.DONE == (done ? env.deliver(running.ticket(), left)
                    : env.giveBack(running.ticket(), running.recipe(), left));
            if (!kept) {
                drops.addAll(left);
            }
            if (done) {
                env.finished(running);
            }
        }
        for (Order<ItemStack> order : state.queue()) {
            if (order.ticket() == null || env.giveBack(order.ticket(), order.recipe(), order.items()) != StationLogic.Delivery.DONE) {
                drops.addAll(order.items());
            }
        }
        state.chains().forEach(chain -> drops.addAll(chain.pool()));
        if (dropItself) {
            kitchen().items().create(ItemRef.own(state.kind().id()), 1).ifPresent(drops::add);
        }
        Location center = station.block().getLocation().add(0.5, 0.5, 0.5);
        for (ItemStack item : drops) {
            if (item != null) {
                station.block().getWorld().dropItemNaturally(center, item);
            }
        }
        gone(station);
        removed.accept(station);
        return true;
    }

    public void load(Chunk chunk) {
        each(repository.load(chunk), station -> {
            if (station.locked()) {
                LOG.warning("No se entienden los datos de la estación de " + where(station) + ": queda bloqueada, sin tocarlos.");
            } else if (station.block().getType() != CARRIER) {
                remove(station, true, false);
            } else {
                catchUp(station);
            }
        });
    }

    /** Una estación que falla no detiene a las demás. */
    void each(Collection<Station> stations, Consumer<Station> action) {
        for (Station station : stations) {
            try {
                action.accept(station);
            } catch (RuntimeException e) {
                if (failed.add(station)) {
                    LOG.log(Level.SEVERE, "Falla la estación de " + where(station), e);
                }
            }
        }
    }

    private static String where(Station station) {
        Block b = station.block();
        return b.getWorld().getName() + " " + b.getX() + " " + b.getY() + " " + b.getZ();
    }

    /** Como {@link #advance}, sin tocar el modelo: sus entidades aún no han llegado. */
    private void catchUp(Station station) {
        StationState<ItemStack> state = station.state();
        long before = state.revision();
        run(station);
        if (state.revision() != before) {
            repository.save(station);
        }
        station.lit(StationLogic.cooking(state, env(station).heat()));
    }

    /** Las entidades llegan después que el chunk: es cuando se puede saber si falta o sobra algún modelo. */
    public void entitiesLoaded(Chunk chunk, List<Entity> entities) {
        displays.reconcile(entities, repository.loaded().stream().filter(s -> s.block().getChunk().equals(chunk)).toList(),
                repository::get);
    }

    /** Al cerrar el plugin. */
    public void close() {
        each(repository.loaded(), station -> {
            repository.save(station);
            displays.hide(station);
            gone(station);
        });
    }

    /** Descargar un mundo entero no avisa chunk por chunk. */
    public void unload(World world) {
        repository.loaded().stream().map(s -> s.block().getChunk()).filter(c -> c.getWorld().equals(world)).distinct().toList()
                .forEach(this::unload);
        repository.forget(world);
    }

    public void unload(Chunk chunk) {
        repository.unload(chunk).forEach(station -> {
            displays.hide(station);
            gone(station);
        });
    }

    // ---- el tiempo

    /** Cada {@link #PERIOD} ticks. */
    public void tick() {
        each(repository.loaded(), station -> {
            if (!station.locked() && (station.state().running() != null || !station.state().queue().isEmpty())) {
                advance(station);
                if (station.lit()) {
                    displays.animate(station, station.block().getWorld().getGameTime() / PERIOD);
                }
            }
        });
    }

    private void advance(Station station) {
        StationState<ItemStack> state = station.state();
        long before = state.revision();
        boolean changed = run(station);
        if (state.revision() != before) {
            repository.save(station);
        }
        boolean lit = StationLogic.cooking(state, env(station).heat());
        if (lit != station.lit()) {
            station.lit(lit);
            displays.show(station);
            changed = true;
        }
        if (changed) {
            displays.showResult(station);
            changed(station);
        }
    }

    private boolean run(Station station) {
        long now = station.block().getWorld().getGameTime();
        long elapsed = Math.clamp(now - station.state().lastTick(), 0, MAX_OFFLINE);
        station.state().lastTick(now);
        return StationLogic.advance(station.state(), elapsed, env(station));
    }

    StationEnv env(Station station) {
        return new StationEnv(kitchen(), station.block(), cooks, deliveries);
    }

    /** Tras cualquier cosa que hizo un jugador: empieza lo que ya pueda empezar, se escribe y se avisa. */
    void touched(Station station) {
        try {
            advance(station);
        } finally {
            repository.save(station); // los ítems ya cambiaron de manos
        }
        displays.showResult(station);
        changed(station);
    }

    // ---- lo que hacen los jugadores

    /** Sigue en su sitio, está cerca, tiene permiso, puede tocar ese terreno y, si es una despensa, tiene acceso. */
    public boolean allowed(Player player, Station station) {
        return reaches(player, station) && opens(player, station) && canBreak.test(player, station.block());
    }

    /** Si una despensa le deja; las demás estaciones no preguntan. */
    public boolean opens(Player player, Station station) {
        return station.state().kind() != StationKind.PANTRY || switch (station.state().access()) {
            case PUBLIC -> true;
            case TRUSTED -> manages(player, station);
            case OWNER -> owns(player, station);
        };
    }

    /** El dueño, alguien de su lista de confianza o quien administra. */
    public boolean manages(Player player, Station station) {
        return owns(player, station) || station.state().trusted().containsKey(player.getUniqueId());
    }

    public boolean owns(Player player, Station station) {
        return station.state().owner().equals(player.getUniqueId()) || player.hasPermission(ADMIN);
    }

    /** Sigue en su sitio, está cerca y tiene permiso. Es lo que se pide para comer en una mesa ajena. */
    public boolean reaches(Player player, Station station) {
        Block block = station.block();
        if (station.locked() || repository.get(block).orElse(null) != station || !player.hasPermission("rpgcooking.use")
                || !player.getWorld().equals(block.getWorld())) {
            return false;
        }
        Location at = player.getLocation();
        double dx = at.getX() - block.getX() - 0.5;
        double dy = at.getY() - block.getY() - 0.5;
        double dz = at.getZ() - block.getZ() - 0.5;
        return dx * dx + dy * dy + dz * dz <= REACH * REACH;
    }

    // ---- los restaurantes

    /** Si ya se leyeron las estaciones de ese sitio: si no, que no haya ninguna no dice nada. */
    public boolean knows(World world, int x, int z) {
        return repository.knows(world, x, z);
    }

    /** Uno de esos de una despensa. */
    public Optional<ItemStack> takeOne(Station pantry, ItemRef ref) {
        List<ItemStack> shelves = pantry.state().outputs();
        for (int i = 0; i < shelves.size(); i++) {
            ItemStack item = shelves.get(i);
            if (item != null && kitchen().matcher().matches(item, ref)) {
                pantry.state().output(i, item.getAmount() == 1 ? null : Larder.copy(item, item.getAmount() - 1));
                touched(pantry);
                return Optional.of(Larder.copy(item, 1));
            }
        }
        return Optional.empty();
    }

    /** Lo devuelve a su despensa o, si no cabe o ya no está, lo suelta donde estaba. */
    public void putBack(Station pantry, ItemStack item) {
        ItemStack rest = repository.get(pantry.block()).orElse(null) == pantry ? StationLogic.put(pantry.state(), item, env(pantry)) : item;
        if (rest != null) {
            pantry.block().getWorld().dropItemNaturally(pantry.block().getLocation().add(0.5, 1.2, 0.5), rest);
        }
        if (rest != item) {
            touched(pantry);
        }
    }

    // ---- la cocina conectada

    /** Las que se tocan por una cara, con ella la primera. Ni el comedor ni el huerto cuentan. */
    public List<Station> connected(Station from) {
        List<Station> out = new ArrayList<>(List.of(from));
        Set<Block> seen = new HashSet<>(Set.of(from.block()));
        for (int i = 0; i < out.size(); i++) {
            for (BlockFace side : SIDES) {
                Block next = out.get(i).block().getRelative(side);
                if (out.size() < CONNECTED && seen.add(next)) {
                    repository.get(next).filter(s -> !s.locked() && s.state().kind().kitchen()).ifPresent(out::add);
                }
            }
        }
        return out;
    }

    /** Lo mismo, sin lo que ese jugador no puede tocar. */
    public List<Station> kitchen(Player player, Station from) {
        return connected(from).stream().filter(s -> opens(player, s) && canBreak.test(player, s.block())).toList();
    }

    /** La estación más cercana de las que tiene a mano, para saber en qué cocina está. */
    public Optional<Station> near(Player player) {
        Location at = player.getLocation();
        return repository.loaded().stream().filter(s -> !s.locked() && s.state().kind().kitchen() && reaches(player, s))
                .sorted(Comparator.comparingDouble(s -> s.block().getLocation().add(0.5, 0.5, 0.5).distanceSquared(at)))
                .filter(s -> allowed(player, s)).findFirst();
    }

    /** Las despensas y los refrigeradores de los que puede sacar. */
    private List<Station> stores(Player player, Station from) {
        return connected(from).stream().filter(s -> s.state().kind() == StationKind.PANTRY || s.state().kind() == StationKind.FRIDGE)
                .filter(s -> opens(player, s) && canBreak.test(player, s.block())).toList();
    }

    /** Los de otros plugins que tocan una estación de esa cocina, como los muebles con almacén. No la alargan: solo se saca de ellos. */
    private List<ItemContainer> containers(Player player, Station from) {
        Map<Block, ItemContainer> out = new LinkedHashMap<>();
        for (Station station : kitchen(player, from)) {
            for (BlockFace side : SIDES) {
                Block next = station.block().getRelative(side);
                if (repository.get(next).isEmpty()) {
                    containers.apply(next).ifPresent(c -> out.putIfAbsent(c.anchor(), c));
                }
            }
        }
        return out.values().stream().filter(c -> c.may(player)).toList();
    }

    Larder larder(Player player, Station at) {
        return larder(player, at, new Larder.Held());
    }

    /** @param held lo sacado en los intentos anteriores */
    Larder larder(Player player, Station at, Larder.Held held) {
        return new Larder(kitchen(), player.getInventory(), stores(player, at), this::touched, containers(player, at), held);
    }

    /** Lo que lleva encima y lo que hay en esa cocina, por ingrediente. */
    public Map<ItemRef, Integer> stock(Player player, Station at) {
        return larder(player, at).count();
    }

    /** Encarga tandas con lo que lleva encima y devuelve cuántas entraron. */
    public int enqueue(Player player, Station station, Recipe recipe, int batches) {
        if (!allowed(player, station) || recipe.station() != station.state().kind()
                || kitchen().content().recipe(recipe.id()).filter(recipe::equals).isEmpty() // cambió al recargar
                || !cooks.knows(player, recipe)) {
            return 0;
        }
        advance(station);
        return enqueue(player, station, recipe, batches, new Larder.Held());
    }

    private int enqueue(Player player, Station station, Recipe recipe, int batches, Larder.Held held) {
        Larder larder = larder(player, station, held);
        List<Map<ItemRef, Integer>> chosen = CookPlan.selections(recipe, larder.count(), Math.min(batches, MAX_BATCHES));
        // Primero se comprueba y después se retira: un encargo rechazado no toca la mochila.
        if (chosen.isEmpty() || StationLogic.check(station.state(), recipe, env(station)) != StationLogic.Result.OK) {
            held.giveBack(player);
            return 0;
        }
        List<List<ItemStack>> taken = larder.take(chosen);
        if (!larder.commit()) {
            return enqueue(player, station, recipe, batches, held);
        }
        held.giveBack(player);
        StationLogic.enqueue(station.state(), recipe, player.getUniqueId(), cooks.hand(player, recipe), taken, env(station));
        touched(station);
        return chosen.size();
    }

    /** Lo que muele el mortero portátil: sin líquidos ni utensilio, que no tiene dónde ponerlos. */
    public static boolean byHand(Recipe recipe) {
        return recipe.station() == StationKind.MORTAR && recipe.water() + recipe.milk() == 0 && recipe.utensil() == null;
    }

    /** Una tanda en el acto con el mortero que lleva en la mano. Lo que no cabe cae a sus pies. */
    public boolean grind(Player player, Recipe recipe) {
        PlayerInventory inventory = player.getInventory();
        ItemStack mortar = inventory.getItemInMainHand();
        if (!byHand(recipe) || !player.hasPermission("rpgcooking.use") || !cooks.knows(player, recipe)
                || CookingItems.id(mortar).flatMap(kitchen().content()::item).filter(i -> MORTAR.equals(i.utensil())).isEmpty()
                || kitchen().content().recipe(recipe.id()).filter(recipe::equals).isEmpty()) {
            return false;
        }
        Larder larder = new Larder(kitchen(), inventory, List.of(), station -> { }, List.of(), new Larder.Held());
        List<Map<ItemRef, Integer>> chosen = CookPlan.selections(recipe, larder.count(), 1);
        if (chosen.isEmpty()) {
            return false;
        }
        Hand hand = cooks.hand(player, recipe);
        List<ItemStack> batch = larder.take(chosen).getFirst();
        larder.commit();
        List<ItemStack> made = StationLogic.results(recipe, batch, null, hand, new StationEnv(kitchen(), player.getLocation().getBlock(), cooks, StationEnv.Deliveries.NONE));
        inventory.setItemInMainHand(CookingItems.damageUtensil(mortar, 1));
        cooks.finished(player.getUniqueId(), recipe, made.getFirst(), hand);
        for (ItemStack item : made) {
            ItemStack rest = give(player, item);
            if (rest != null) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
        return true;
    }

    /** De dónde saldría la calidad de la próxima tanda; vacío si no lleva los ingredientes. */
    public Optional<QualityMath.Guess> guess(Player player, Station station, Recipe recipe) {
        Larder larder = larder(player, station);
        List<Map<ItemRef, Integer>> chosen = CookPlan.selections(recipe, larder.count(), 1);
        StationEnv env = env(station);
        return chosen.isEmpty() ? Optional.empty() : Optional.of(new QualityMath.Guess(
                env.ingredients(recipe, larder.take(chosen).getFirst()),
                env.tool(recipe, station.state().utensil()), cooks.skill(player, recipe)));
    }

    /** Por qué no se puede encargar ahora, sin contar los ingredientes. */
    public StationLogic.Result check(Station station, Recipe recipe) {
        return StationLogic.check(station.state(), recipe, env(station));
    }

    /** Por qué está parada; vacío si cocina o no tiene nada que hacer. */
    public Optional<StationLogic.Wait> waiting(Station station) {
        return StationLogic.waiting(station.state(), env(station));
    }

    /** El calor que recibe de abajo. */
    public Heat heat(Station station) {
        return env(station).heat();
    }

    /** Recoge un resultado; lo que no cabe se queda. {@code revision} es la que vio al pulsar. */
    public boolean take(Player player, Station station, int slot, long revision) {
        if (!allowed(player, station)) {
            return false;
        }
        ItemStack item = StationLogic.take(station.state(), slot, revision);
        if (item == null) {
            return false;
        }
        int amount = item.getAmount();
        ItemStack rest = give(player, station.state().kind() == StationKind.FRIDGE ? kitchen().items().chilled(item) : item);
        if (rest != null) {
            station.state().output(slot, Larder.copy(item, rest.getAmount()));
        }
        touched(station);
        return rest == null || rest.getAmount() < amount;
    }

    public boolean takeAll(Player player, Station station) {
        boolean any = false;
        for (int slot = 0; slot < station.state().outputs().size(); slot++) {
            any |= !station.locked() && take(player, station, slot, station.state().revision());
        }
        return any;
    }

    public boolean cancel(Player player, Station station, int order) {
        if (!allowed(player, station) || order < 0 || order >= station.state().queue().size()
                || station.state().queue().get(order).ticket() != null // ese se cancela en su despensa
                || !StationLogic.cancel(station.state(), order, item -> give(player, item), env(station))) {
            return false;
        }
        touched(station);
        return true;
    }

    /** Mete en la mochila y devuelve lo que no cupo, o null. */
    private static ItemStack give(Player player, ItemStack item) {
        return player.getInventory().addItem(item).values().stream().findFirst().orElse(null);
    }

    public boolean takeUtensil(Player player, Station station) {
        if (!allowed(player, station) || station.state().utensil() == null
                || give(player, station.state().utensil()) != null) {
            return false;
        }
        station.state().utensil(null);
        touched(station);
        return true;
    }

    /** Usa en la estación lo que hay en ese hueco de la mochila: agua, leche, combustible o utensilio. */
    public boolean insert(Player player, Station station, int slot) {
        if (!allowed(player, station)) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack item = inventory.getItem(slot);
        if (item == null || !insert(inventory, slot, item, station.state())) {
            return false;
        }
        touched(station);
        return true;
    }

    /** Guarda en una despensa lo que hay en ese hueco de la mochila; lo que no cabe se queda. */
    public boolean store(Player player, Station pantry, int slot) {
        PlayerInventory inventory = player.getInventory();
        ItemStack item = inventory.getItem(slot);
        if (!allowed(player, pantry) || pantry.state().kind() != StationKind.PANTRY || item == null || !keeps(item)) {
            return false;
        }
        ItemStack rest = StationLogic.put(pantry.state(), item.clone(), env(pantry));
        if (rest != null && rest.getAmount() == item.getAmount()) {
            return false;
        }
        inventory.setItem(slot, rest);
        touched(pantry);
        return true;
    }

    /** Lo que admite una despensa: lo nuestro y lo de Minecraft que se come, se cocina, arde o lleva líquido. */
    public boolean keeps(ItemStack item) {
        if (CookingItems.id(item).isPresent()) {
            return true;
        }
        return kitchen().matcher().ref(item).filter(ref -> isLiquid(item) || kitchen().fuel().containsKey(item.getType())
                || kitchen().content().nutrition().foods().containsKey(ref) || !kitchen().content().using(ref).isEmpty()
                || kitchen().content().recipes().stream().anyMatch(r -> ref.equals(r.vessel()))).isPresent();
    }

    /** Solo su dueño. */
    public boolean access(Player player, Station pantry, StationState.Access access) {
        if (!allowed(player, pantry) || !owns(player, pantry)) {
            return false;
        }
        pantry.state().access(access);
        touched(pantry);
        return true;
    }

    /** Añade a esa persona a la lista de confianza, y se la abre, o la quita con el nombre en null. Solo su dueño. */
    public boolean trust(Player player, Station pantry, UUID friend, String name) {
        if (!allowed(player, pantry) || !owns(player, pantry)) {
            return false;
        }
        pantry.state().trust(friend, name);
        if (name != null && pantry.state().access() == StationState.Access.OWNER) {
            pantry.state().access(StationState.Access.TRUSTED); // si no, añadirla no serviría de nada
        }
        touched(pantry);
        return true;
    }

    /** Un líquido, que se puede echar con el ítem en la mano sin abrir el menú. */
    public boolean isLiquid(ItemStack item) {
        return item != null && kitchen().matcher().ref(item).filter(r -> r.type().equals(ItemRef.VANILLA)).isPresent()
                && switch (item.getType()) {
                    case WATER_BUCKET, MILK_BUCKET, BUCKET, GLASS_BOTTLE -> true;
                    case POTION -> isWater(item);
                    default -> false;
                };
    }

    private static boolean isWater(ItemStack item) {
        return item.getItemMeta() instanceof PotionMeta meta && meta.getBasePotionType() == PotionType.WATER;
    }

    private boolean insert(PlayerInventory inventory, int slot, ItemStack item, StationState<ItemStack> state) {
        StationKind kind = state.kind();
        List<Recipe> recipes = kitchen().content().recipesAt(kind);
        Optional<CookItem> def = CookingItems.id(item).flatMap(kitchen().content()::item);
        if (def.isPresent()) {
            String utensil = def.get().utensil();
            if (utensil == null || recipes.stream().noneMatch(r -> utensil.equals(r.utensil()))) {
                return false;
            }
            inventory.setItem(slot, state.utensil());
            state.utensil(item.clone());
            return true;
        }
        if (kind.burnsFuel() && kitchen().fuel().containsKey(item.getType()) && !isLiquid(item)
                && kitchen().matcher().ref(item).isPresent()) {
            if (state.fuel() >= FULL_FUEL) {
                return false;
            }
            state.fuel(state.fuel() + kitchen().fuel().get(item.getType()));
            spend(inventory, slot, item);
            return true;
        }
        if (!isLiquid(item)) {
            return false;
        }
        boolean sink = kind == StationKind.SINK;
        boolean water = recipes.stream().anyMatch(r -> r.water() > 0);
        boolean milk = recipes.stream().anyMatch(r -> r.milk() > 0);
        return switch (item.getType()) {
            case BUCKET -> sink && exchange(inventory, slot, item, WATER_BUCKET);
            case GLASS_BOTTLE -> sink && exchange(inventory, slot, item, WATER_BOTTLE);
            case WATER_BUCKET -> water && state.water() + BUCKET <= Recipe.TANK
                    && exchange(inventory, slot, item, EMPTY_BUCKET) && water(state, BUCKET);
            case POTION -> water && state.water() < Recipe.TANK && exchange(inventory, slot, item, EMPTY_BOTTLE)
                    && water(state, 1);
            case MILK_BUCKET -> {
                if (!milk || state.milk() + BUCKET > Recipe.TANK || !exchange(inventory, slot, item, EMPTY_BUCKET)) {
                    yield false;
                }
                state.milk(state.milk() + BUCKET);
                yield true;
            }
            default -> false;
        };
    }

    private static boolean water(StationState<ItemStack> state, int amount) {
        state.water(state.water() + amount);
        return true;
    }

    /** Cambia uno por su recipiente; si no hay dónde ponerlo, no cambia nada. */
    private boolean exchange(PlayerInventory inventory, int slot, ItemStack item, ItemRef result) {
        ItemStack made = kitchen().items().create(result, 1).orElse(null);
        if (made == null) {
            return false;
        }
        if (item.getAmount() == 1) {
            inventory.setItem(slot, made);
            return true;
        }
        if (!inventory.addItem(made).isEmpty()) {
            return false;
        }
        spend(inventory, slot, item);
        return true;
    }

    private static void spend(PlayerInventory inventory, int slot, ItemStack item) {
        inventory.setItem(slot, item.getAmount() == 1 ? null : Larder.copy(item, item.getAmount() - 1));
    }

    // ---- menús abiertos

    /** Uno por jugador: el último menú que abrió sobre ella. */
    public void watch(Station station, Player player, Viewer viewer) {
        viewers.computeIfAbsent(station, k -> new ConcurrentHashMap<>()).put(player.getUniqueId(), viewer);
    }

    public void unwatch(Station station, Player player) {
        viewers.computeIfPresent(station, (k, all) -> {
            all.remove(player.getUniqueId());
            return all.isEmpty() ? null : all;
        });
    }

    private void changed(Station station) {
        List.copyOf(viewers.getOrDefault(station, Map.of()).values()).forEach(Viewer::changed);
    }

    private void gone(Station station) {
        Map<UUID, Viewer> all = viewers.remove(station);
        if (all != null) {
            all.values().forEach(Viewer::gone);
        }
    }
}
