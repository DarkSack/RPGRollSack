package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.StationListener;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Los cultivos del mundo. Qué es cada planta y cuánto ha crecido está en su chunk; el bloque es solo su aspecto, y si algo lo
 * cambia se repone. No hay una tarea por planta: un barrido recorre los chunks con un tope de tiempo por tick. Solo el hilo principal.
 */
public final class CropService {

    /** Cada cuántos ticks se revisa un chunk, como mucho. */
    static final int PERIOD = 100;
    private static final long BUDGET_NANOS = 500_000;
    private static final double SPARE_SEED = 0.25;
    private static final double BONE_MEAL = 0.25;
    public static final int MIN_LIGHT = 9;
    private static final Set<Material> SOUL = EnumSet.of(Material.SOUL_SAND, Material.SOUL_SOIL);
    private static final List<String> LOGS = List.of("_LOG", "_WOOD", "_STEM", "_HYPHAE");
    private static final ItemRef COMPOST = ItemRef.own("compost");
    private static final ItemRef GROWTH = ItemRef.own("growth_fertilizer");
    private static final ItemRef YIELD = ItemRef.own("yield_fertilizer");
    private static final ItemRef FINE = ItemRef.own("quality_fertilizer");

    private static final Set<Material> AIR = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);
    /** Lo que una planta aparta al ponerse. */
    static final Set<Material> WEEDS = EnumSet.of(Material.SHORT_GRASS, Material.FERN, Material.LEAF_LITTER, Material.VINE);
    private static final Set<Material> DIRT = EnumSet.of(Material.FARMLAND, Material.DIRT, Material.GRASS_BLOCK, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MOSS_BLOCK, Material.MUD, Material.MYCELIUM);

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);
    /** Con más tiempo sin mirarla que este, es que su chunk no estaba. */
    private static final int AWAY = PERIOD * 4;

    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    public enum Result { OK, NO_SOIL, NO_ROOM, FULL, DENIED }

    /**
     * @param offlineTicks lo más que crece de golpe al volver a cargarse
     * @param perChunk     plantas que caben en un chunk
     */
    public record Settings(int offlineTicks, int perChunk, Advanced advanced) {
    }

    /** Lo de la agricultura avanzada que está encendido. */
    public record Advanced(boolean planters, boolean trellises, boolean greenhouse, boolean crosses, boolean seasons) {
    }

    /** Lo que se recogió a mano. */
    public interface Harvested {
        void accept(Player player, Spot spot, List<ItemStack> items);
    }

    /** Lo que una planta mira a su alrededor. */
    public interface Ground {
        Climate climate(Block block);

        boolean wet(Block soil);

        /** Si ese bloque tiene la luz que pide el cultivo. */
        boolean lit(Block block, Crop.Light light);

        /** Si es agua quieta, con aire encima y un bloque firme debajo. */
        boolean shallow(Block water);

        /** Si ese bloque es una maceta. */
        boolean planter(Block soil);

        /** Si la planta tiene un enrejado al lado. */
        boolean trellis(Block plant);

        /** Si está dentro de un invernadero. */
        boolean sheltered(Block plant);

        /** Null donde no hay estaciones. */
        Season season(Block plant);

        /** El nombre del bioma, como {@code birch_forest}. */
        String biome(Block block);
    }

    /** Pone los bloques de un árbol, si nadie lo impide. */
    public interface Grower {
        boolean grow(Block sapling, Map<Block, Material> cells);
    }

    /**
     * Una planta y dónde está.
     *
     * @param block el de abajo, en una alta
     * @param crop  null si ya no está en los YAML
     */
    public record Spot(Block block, Plant plant, Crop crop, Soil soil) {

        /** Un árbol joven no se cosecha: espera sitio para crecer. */
        public boolean ready() {
            return crop != null && plant.ripe() && (plant.fruit || crop.form() != Crop.Form.TREE);
        }
    }

    private record Turn(Chunk chunk, long due) {
    }

    private final Supplier<Kitchen> kitchen;
    private final CropRepository repository;
    private final CropSkin skin;
    private final Ground ground;
    private final BiPredicate<Player, Block> canBreak;
    private final StationListener.PlaceCheck canPlace;
    private final Grower grower;
    private final RandomGenerator random;
    private final Supplier<Settings> settings;
    private final ToDoubleFunction<Player> farmer;
    private final Deque<Turn> turns = new ArrayDeque<>();
    private final Set<Chunk> queued = new HashSet<>();
    private final Set<Block> touched = new HashSet<>();
    /** Los que ya se avisó que fallan. */
    private final Set<Block> failed = new HashSet<>();
    private Harvested harvested = (player, spot, items) -> { };
    private long clock;

    /** @param farmer los puntos de calidad que pone quien cosecha a mano */
    public CropService(Supplier<Kitchen> kitchen, CropRepository repository, CropSkin skin, Ground ground,
            BiPredicate<Player, Block> canBreak, StationListener.PlaceCheck canPlace, Grower grower, RandomGenerator random,
            Supplier<Settings> settings, ToDoubleFunction<Player> farmer) {
        this.kitchen = kitchen;
        this.repository = repository;
        this.skin = skin;
        this.ground = ground;
        this.canBreak = canBreak;
        this.canPlace = canPlace;
        this.grower = grower;
        this.random = random;
        this.settings = settings;
        this.farmer = farmer;
    }

    /** Lo que hacer después de cada cosecha a mano. */
    public void onHarvest(Harvested action) {
        harvested = action;
    }

    public Kitchen kitchen() {
        return kitchen.get();
    }

    public Ground ground() {
        return ground;
    }

    // ---- qué hay

    /**
     * La planta de ese bloque, también por su mitad de arriba. Si algo quitó su bloque sin avisar, como WorldEdit, ya no cuenta;
     * el registro se limpia en la siguiente vuelta.
     */
    public Optional<Spot> at(Block block) {
        return registered(block).filter(spot -> skin.carries(spot.block()));
    }

    /** Lo mismo, aunque su bloque ya sea otro. */
    Optional<Spot> registered(Block block) {
        Field field = repository.get(block.getChunk());
        if (field == null) {
            return Optional.empty();
        }
        Plant plant = field.plants.get(Cell.of(block));
        if (plant == null) {
            Block below = block.getRelative(BlockFace.DOWN);
            Plant base = field.plants.get(Cell.of(below));
            return base != null && tall(crop(base), base) ? Optional.of(spot(field, below, base)) : Optional.empty();
        }
        return Optional.of(spot(field, block, plant));
    }

    private Spot spot(Field field, Block block, Plant plant) {
        return new Spot(block, plant, crop(plant), plant.fruit ? Soil.FRESH
                : field.soils.getOrDefault(Cell.of(block.getRelative(BlockFace.DOWN)), Soil.FRESH));
    }

    /** Null si ya no está en los YAML, o si es la fruta de uno que dejó de ser árbol. */
    private Crop crop(Plant plant) {
        return kitchen().content().crop(plant.crop).filter(c -> !plant.fruit || c.form() == Crop.Form.TREE).orElse(null);
    }

    /** El bloque de una planta que no está registrada: copiado con WorldEdit, devuelto al deshacer o de un chunk bloqueado. */
    public boolean leftover(Block block) {
        return skin.onlyOurs(block) && registered(block).isEmpty();
    }

    /** Si no se entienden los datos de su chunk: ahí no se toca nada. */
    public boolean locked(Block block) {
        Field field = repository.get(block.getChunk());
        return field != null && field.locked;
    }

    /**
     * Quita un resto sin soltar nada, que el juego lo tomaría por hilo. En un chunk bloqueado lo deja.
     *
     * @return si era un resto
     */
    public boolean brush(Block block) {
        if (!leftover(block)) {
            return false;
        }
        if (!locked(block)) {
            skin.clear(block);
        }
        return true;
    }

    private static boolean tall(Crop crop, Plant plant) {
        return crop != null && crop.form() == Crop.Form.TALL && plant.stage >= CropLook.TALL_FROM;
    }

    static boolean free(Block block) {
        return AIR.contains(block.getType()) || WEEDS.contains(block.getType());
    }

    private boolean isBed(Crop crop, Block soil) {
        Material type = soil.getType();
        if ((crop.bed() == Crop.Bed.FARMLAND || crop.bed() == Crop.Bed.DIRT) && crop.form() != Crop.Form.TREE && ground.planter(soil)) {
            return true;
        }
        return switch (crop.bed()) {
            case FARMLAND -> type == Material.FARMLAND;
            case DIRT -> DIRT.contains(type);
            case WATER -> type == Material.WATER && ground.shallow(soil);
            case LOG -> LOGS.stream().anyMatch(type.name()::endsWith);
            case SOUL -> SOUL.contains(type);
        };
    }

    /** Si no le falta su suelo; a la fruta, su hoja. */
    private boolean held(Spot spot) {
        return spot.plant().fruit ? spot.block().getRelative(BlockFace.UP).getType() == spot.crop().tree().leaves()
                : isBed(spot.crop(), spot.block().getRelative(BlockFace.DOWN));
    }

    /** Si el juego va a romper ese bloque solo porque cambió un vecino, y a la planta no le falta nada. */
    boolean spared(Block block) {
        return skin.fragile(block) && at(block).filter(spot -> spot.crop() == null || held(spot)).isPresent();
    }

    public double speed(Spot spot) {
        return speed(spot, sheltered(spot));
    }

    private double speed(Spot spot, boolean sheltered) {
        Block block = spot.block();
        return !ground.lit(block, spot.crop().light()) ? 0 : CropLogic.speed(spot.crop(), sheltered || spot.crop().likes(ground.climate(block)),
                ground.wet(block.getRelative(BlockFace.DOWN)), spot.soil(), spot.plant())
                * (climbs(spot) ? CropLogic.CLIMBING : 1) * (sheltered ? 1 : CropLogic.season(spot.crop(), season(spot)));
    }

    /** Si el invernadero en que está le quita el clima y las estaciones del año. */
    public boolean sheltered(Spot spot) {
        return advanced().greenhouse() && ground.sheltered(spot.block());
    }

    /** Si es una trepadora con su enrejado. */
    public boolean climbs(Spot spot) {
        return advanced().trellises() && kitchen().content().climbers().contains(spot.crop().id()) && ground.trellis(spot.block());
    }

    /** La estación del año que le cuenta, o null. */
    public Season season(Spot spot) {
        return advanced().seasons() ? ground.season(spot.block()) : null;
    }

    /** Los cruces que pueden dar la semilla de ese cultivo; ninguno, si están apagados. */
    public List<Cross> crosses(Crop crop) {
        return advanced().crosses() ? kitchen().content().crosses().stream().filter(c -> c.gives().equals(crop.id())).toList() : List.of();
    }

    public Advanced advanced() {
        return settings.get().advanced();
    }

    static boolean isSoil(Material type) {
        return DIRT.contains(type) || SOUL.contains(type);
    }

    public boolean allowed(Player player, Block block) {
        return player.hasPermission("rpgcooking.use") && canBreak.test(player, block);
    }

    // ---- lo que hacen los jugadores

    /** @param soil la tierra; la planta va encima. Quien llama gasta la semilla. */
    public Result plant(Player player, Block soil, Crop crop, ItemStack seed) {
        Block block = soil.getRelative(BlockFace.UP);
        if (!isBed(crop, soil) || ground.planter(soil) && !advanced().planters()) {
            return Result.NO_SOIL;
        }
        if (!free(block) || at(block).isPresent()) {
            return Result.NO_ROOM;
        }
        if (!player.hasPermission("rpgcooking.use") || !canPlace.allows(player, block, seed)) {
            return Result.DENIED;
        }
        Field field = repository.getOrCreate(block.getChunk());
        if (field.locked) {
            return Result.DENIED;
        }
        if (field.plants.size() >= settings.get().perChunk()) {
            return Result.FULL;
        }
        Plant old = field.plants.get(Cell.of(block)); // sin su bloque, que si no no se llega aquí
        Block top = block.getRelative(BlockFace.UP);
        if (old != null && tall(crop(old), old) && skin.carries(top)) {
            skin.clear(top);
        }
        put(block, new Plant(crop.id(), now(block)));
        repository.save(block.getChunk());
        return Result.OK;
    }

    private void put(Block block, Plant plant) {
        repository.getOrCreate(block.getChunk()).plants.put(Cell.of(block), plant);
        enqueue(block.getChunk(), clock + PERIOD, false);
        skin.show(block, CropLook.look(crop(plant), plant));
    }

    /** Recoge lo maduro y lo da en mano; lo que no cabe cae a sus pies. */
    public boolean harvest(Player player, Block at) {
        Spot spot = at(at).filter(Spot::ready).orElse(null);
        if (spot == null || !allowed(player, spot.block())) {
            return false;
        }
        Optional<ItemStack> crossed = cross(spot);
        List<ItemStack> items = gather(spot, farmer.applyAsDouble(player));
        crossed.ifPresent(items::add);
        harvested.accept(player, spot, List.copyOf(items));
        for (ItemStack item : items) {
            player.getInventory().addItem(item).values()
                    .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        }
        return true;
    }

    /**
     * Lo recoge una máquina o un trabajador: sin los puntos de quien cosecha a mano, sin cruces y sin contar como cosecha suya.
     *
     * @param owner en nombre de quién; null si quien llama ya miró si se puede tocar
     * @return nada si no estaba maduro o no se puede
     */
    public List<ItemStack> collect(Player owner, Block at) {
        Spot spot = at(at).filter(Spot::ready).orElse(null);
        return spot == null || owner != null && !allowed(owner, spot.block()) ? List.of() : gather(spot, 0);
    }

    private List<ItemStack> gather(Spot spot, double extra) {
        List<ItemStack> items = reap(spot, true, extra);
        dress(spot.block(), spot.plant(), spot.crop());
        repository.save(spot.block().getChunk());
        return items;
    }

    /** A veces, con otra madura al lado, sale la semilla de un tercer cultivo. */
    private Optional<ItemStack> cross(Spot spot) {
        if (!advanced().crosses() || spot.plant().fruit) {
            return Optional.empty();
        }
        for (BlockFace side : SIDES) {
            Spot other = at(spot.block().getRelative(side)).filter(s -> s.ready() && !s.plant().fruit).orElse(null);
            for (Cross cross : other == null ? List.<Cross>of() : kitchen().content().crosses()) {
                if (cross.of(spot.crop().id(), other.crop().id()) && random.nextDouble() < cross.chance()) {
                    return kitchen().content().crop(cross.gives()).flatMap(crop -> kitchen().items().create(crop.seed(), 1));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Lo que da una madura. Le baja la fertilidad a su tierra y deja la planta como queda.
     *
     * @param extra los puntos de calidad que pone quien cosecha
     */
    private List<ItemStack> reap(Spot spot, boolean replant, double extra) {
        Crop crop = spot.crop();
        Block block = spot.block();
        Quality quality = CropLogic.quality(spot.plant(), crop, sheltered(spot) || crop.likes(ground.climate(block)), ground.wet(block.getRelative(BlockFace.DOWN)), spot.soil(),
                extra, random);
        int amount = CropLogic.harvest(spot.plant(), crop, spot.soil(), random) + CropLogic.bonus(extra, random)
                + (climbs(spot) ? 1 : 0);
        spot.plant().lastTick = now(spot.block());
        int seeds = 0;
        if (!spot.plant().fruit) {
            soil(spot.block(), spot.soil().harvested(crop.id()));
            seeds = 1 + (random.nextDouble() < SPARE_SEED ? 1 : 0) - (replant && crop.regrow() == Crop.REPLANT ? 1 : 0);
        }
        List<ItemStack> out = new ArrayList<>();
        kitchen().items().fresh(crop.item(), amount).map(item -> kitchen().items().graded(item, quality)).ifPresent(out::add);
        if (seeds > 0) {
            kitchen().items().create(crop.seed(), seeds).ifPresent(out::add);
        }
        return out;
    }

    private void soil(Block plant, Soil soil) {
        repository.getOrCreate(plant.getChunk()).soils.put(Cell.of(plant.getRelative(BlockFace.DOWN)), soil);
    }

    /** Compost, abonos y harina de hueso. Gasta uno solo si sirve de algo. */
    public boolean feed(Player player, Block at, ItemStack item) {
        Spot spot = at(at).filter(s -> s.crop() != null).orElse(null);
        ItemRef food = foodOf(item);
        if (spot == null || food == null || !allowed(player, spot.block())) {
            return false;
        }
        Plant plant = spot.plant();
        boolean sapling = spot.crop().form() == Crop.Form.TREE && !plant.fruit;
        if (food.equals(COMPOST)) {
            if (plant.fruit || spot.soil().fertility() >= 100) {
                return false;
            }
            soil(spot.block(), spot.soil().composted());
        } else if (food.equals(GROWTH)) {
            if (plant.boosted || plant.ripe()) {
                return false;
            }
            plant.boosted = true;
        } else if (food.equals(YIELD)) {
            if (plant.rich || sapling) {
                return false;
            }
            plant.rich = true;
        } else if (food.equals(FINE)) {
            if (plant.fine || sapling) {
                return false;
            }
            plant.fine = true;
        } else {
            int max = maxStage(spot);
            if (plant.stage >= max) {
                return false;
            }
            plant.progress += CropLogic.ticks(spot.crop(), plant) * BONE_MEAL;
            CropLogic.advance(plant, spot.crop(), 0, 0, max);
            dress(spot.block(), plant, spot.crop());
        }
        repository.save(spot.block().getChunk());
        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }
        return true;
    }

    /** Lo que abona, o null. */
    public static ItemRef foodOf(ItemStack item) {
        if (item == null) {
            return null;
        }
        Optional<ItemRef> own = CookingItems.id(item).map(ItemRef::own);
        if (own.isPresent()) {
            return own.filter(r -> r.equals(COMPOST) || r.equals(GROWTH) || r.equals(YIELD) || r.equals(FINE)).orElse(null);
        }
        return item.getType() == Material.BONE_MEAL ? new ItemRef(ItemRef.VANILLA, "bone_meal") : null;
    }

    /**
     * Un jugador la rompe. La fruta se recoge, pero sigue colgada: para quitarla se quita su hoja.
     *
     * @return false si no pasó nada
     */
    public boolean breakAt(Player player, Block at, boolean drops) {
        Spot spot = at(at).orElse(null);
        if (spot == null || !allowed(player, spot.block())) {
            return false;
        }
        return spot.plant().fruit && spot.crop() != null ? harvest(player, at) : pop(at, drops);
    }

    /** Quita la planta entera; si suelta algo, es lo maduro o su semilla. */
    public boolean pop(Block at, boolean drops) {
        Spot spot = at(at).orElse(null);
        return spot != null && remove(spot, drops);
    }

    private boolean remove(Spot spot, boolean drops) {
        Block block = spot.block();
        List<ItemStack> items = new ArrayList<>();
        Block top = block.getRelative(BlockFace.UP);
        // Antes de cosechar, que le cambia la etapa. De un cultivo que ya no está en los YAML no se sabe si era alto.
        boolean two = tall(spot.crop(), spot.plant()) || spot.crop() == null && skin.carries(top) && at(top).isEmpty();
        if (drops && spot.ready()) {
            items = reap(spot, false, 0);
        } else if (drops && spot.crop() != null && !spot.plant().fruit) {
            kitchen().items().create(spot.crop().seed(), 1).ifPresent(items::add);
        }
        repository.get(block.getChunk()).plants.remove(Cell.of(block));
        drop(block, two);
        repository.save(block.getChunk());
        Location center = block.getLocation().add(0.5, 0.3, 0.5);
        items.forEach(item -> block.getWorld().dropItemNaturally(center, item));
        return true;
    }

    /** Quita el aspecto. Si ya hay otro bloque, no lo toca. */
    private void drop(Block block, boolean two) {
        for (Block b : two ? List.of(block, block.getRelative(BlockFace.UP)) : List.of(block)) {
            if (skin.carries(b)) {
                skin.clear(b);
            } else {
                skin.forget(b);
            }
        }
    }

    /** Al romper hierba u hojas: a veces cae una semilla de ese clima. */
    public void findSeed(Block block) {
        if (kitchen().content().crops().stream().noneMatch(c -> c.source().blocks().contains(block.getType()))) {
            return;
        }
        SeedFinder.find(kitchen().content().crops(), block.getType(), ground.climate(block), ground.biome(block), random)
                .flatMap(crop -> kitchen().items().create(crop.seed(), 1))
                .ifPresent(seed -> block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.3, 0.5), seed));
    }

    // ---- el tiempo

    public void load(Chunk chunk) {
        Field field = repository.load(chunk);
        if (field == null) {
            return;
        }
        if (field.locked) {
            LOG.warning("No se entienden los cultivos del chunk " + chunk.getX() + " " + chunk.getZ() + " de "
                    + chunk.getWorld().getName() + ": quedan bloqueados, sin tocarlos.");
        } else {
            enqueue(chunk, clock, true);
        }
    }

    /** Descargar un mundo entero no avisa chunk por chunk. */
    public void unload(World world) {
        repository.loaded().stream().filter(c -> c.getWorld().equals(world)).forEach(this::unload);
    }

    public void unload(Chunk chunk) {
        Field field = repository.unload(chunk);
        if (field != null) {
            field.plants.keySet().forEach(cell -> {
                Block block = block(chunk, cell);
                skin.forget(block);
                skin.forget(block.getRelative(BlockFace.UP));
            });
        }
    }

    public void close() {
        repository.loaded().forEach(this::unload);
    }

    private void enqueue(Chunk chunk, long due, boolean first) {
        if (queued.add(chunk)) {
            if (first) {
                turns.addFirst(new Turn(chunk, due));
            } else {
                turns.addLast(new Turn(chunk, due));
            }
        }
    }

    /** Algo cambió junto a ese bloque: se mira al acabar, cuando el mundo ya está como queda. */
    public void touched(Block block) {
        touched.add(block);
    }

    /** Cada tick: primero lo que hay que reponer y luego los chunks a los que les toca, hasta agotar el tiempo. */
    public void tick() {
        clock++;
        if (!touched.isEmpty()) {
            List<Block> now = List.copyOf(touched);
            touched.clear();
            now.forEach(block -> guarded(block, () -> at(block).ifPresent(this::repair)));
        }
        long end = System.nanoTime() + BUDGET_NANOS;
        while (!turns.isEmpty() && turns.peek().due() <= clock && System.nanoTime() < end) {
            Chunk chunk = turns.poll().chunk();
            queued.remove(chunk);
            Field field = repository.get(chunk);
            if (field == null || field.locked) {
                continue;
            }
            sweep(chunk, field);
            if (repository.get(chunk) != null) {
                enqueue(chunk, clock + PERIOD, false);
            }
        }
    }

    /** Una planta que falla no para a las demás, y se avisa una vez. */
    private void guarded(Block block, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            if (failed.add(block)) {
                LOG.log(Level.SEVERE, "Falla el cultivo de " + block.getX() + " " + block.getY() + " " + block.getZ() + " en "
                        + block.getWorld().getName() + " (" + registered(block).map(s -> s.plant().crop).orElse("?") + ")", e);
            }
        }
    }

    private void sweep(Chunk chunk, Field field) {
        boolean[] changed = {false};
        for (Map.Entry<Cell, Plant> e : List.copyOf(field.plants.entrySet())) {
            if (field.plants.get(e.getKey()) == e.getValue()) { // un árbol que crece quita su brote
                Block block = block(chunk, e.getKey());
                guarded(block, () -> changed[0] |= grow(spot(field, block, e.getValue())));
            }
        }
        if (changed[0]) {
            repository.save(chunk);
        }
    }

    private static Block block(Chunk chunk, Cell cell) {
        return chunk.getWorld().getBlockAt((chunk.getX() << 4) + cell.x(), cell.y(), (chunk.getZ() << 4) + cell.z());
    }

    /** @return si hay que escribir el chunk; por el tiempo que pasa no hace falta, que la hora ya guardada lo cuenta */
    private boolean grow(Spot spot) {
        long now = now(spot.block());
        boolean away = now - spot.plant().lastTick > AWAY;
        long elapsed = Math.clamp(now - spot.plant().lastTick, 0, settings.get().offlineTicks());
        spot.plant().lastTick = now;
        if (spot.crop() == null || !repair(spot)) {
            return false;
        }
        Plant plant = spot.plant();
        if (plant.ripe() && (plant.fruit || spot.crop().form() != Crop.Form.TREE)) {
            return false; // solo espera a que la cosechen
        }
        boolean sheltered = sheltered(spot);
        boolean changed = CropLogic.advance(plant, spot.crop(), elapsed, speed(spot, away ? plant.sheltered : sheltered), maxStage(spot));
        if (plant.ripe() && spot.crop().form() == Crop.Form.TREE && !plant.fruit && raise(spot)) {
            return true;
        }
        if (changed) {
            dress(spot.block(), plant, spot.crop());
        }
        boolean moved = plant.sheltered != sheltered;
        plant.sheltered = sheltered;
        return changed || moved;
    }

    private int maxStage(Spot spot) {
        return spot.crop().form() == Crop.Form.TALL && spot.plant().stage < CropLook.TALL_FROM
                && !free(spot.block().getRelative(BlockFace.UP)) ? CropLook.TALL_FROM - 1 : Crop.RIPE;
    }

    /** Si no puede seguir creciendo por falta de sitio. */
    public boolean cramped(Spot spot) {
        return !spot.plant().fruit && (spot.plant().stage >= maxStage(spot)
                || spot.plant().ripe() && spot.crop().form() == Crop.Form.TREE && Trees.cells(spot.block(), spot.crop().tree()).isEmpty());
    }

    /** El árbol joven se hace grande, con su fruta verde colgando. */
    private boolean raise(Spot spot) {
        Block sapling = spot.block();
        Map<Block, Material> cells = Trees.cells(sapling, spot.crop().tree()).orElse(null);
        if (cells == null || !grower.grow(sapling, cells)) {
            return false;
        }
        repository.get(sapling.getChunk()).plants.remove(Cell.of(sapling));
        skin.forget(sapling);
        for (Block at : Trees.fruits(sapling)) {
            if (repository.getOrCreate(at.getChunk()).locked) {
                continue;
            }
            Plant fruit = new Plant(spot.crop().id(), now(at));
            fruit.fruit = true;
            fruit.stage = Crop.RIPE - 1;
            put(at, fruit);
            repository.save(at.getChunk());
        }
        return true;
    }

    /**
     * Deja el bloque como tiene que verse. Sin su tierra o su hoja, la planta cae; si otro bloque ocupó su sitio, se olvida.
     *
     * @return si la planta sigue ahí
     */
    private boolean repair(Spot spot) {
        Block block = spot.block();
        Crop crop = spot.crop();
        if (crop == null) {
            return true;
        }
        if (!skin.carries(block)) {
            remove(spot, false);
            return false;
        }
        Block top = block.getRelative(BlockFace.UP);
        boolean two = tall(crop, spot.plant());
        if (!held(spot) || two && !skin.carries(top) && !free(top)) {
            remove(spot, true);
            return false;
        }
        String look = CropLook.look(crop, spot.plant());
        if (!skin.shows(block, look) || two && !skin.shows(top, look + CropLook.TOP)) {
            dress(block, spot.plant(), crop);
        }
        return true;
    }

    private void dress(Block block, Plant plant, Crop crop) {
        String look = CropLook.look(crop, plant);
        skin.show(block, look);
        Block top = block.getRelative(BlockFace.UP);
        if (tall(crop, plant)) {
            skin.show(top, look + CropLook.TOP);
        } else if (crop.form() == Crop.Form.TALL && skin.carries(top)) {
            skin.clear(top);
        }
    }

    private static long now(Block block) {
        return block.getWorld().getGameTime();
    }
}
