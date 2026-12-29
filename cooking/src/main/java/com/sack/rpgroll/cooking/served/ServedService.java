package com.sack.rpgroll.cooking.served;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Feast;
import org.bukkit.GameMode;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Servir un plato en una mesa, comérselo y recogerlo. Siempre cambia primero la entidad y después se entrega algo. */
public final class ServedService {

    public enum Result { OK, DENIED, NO_ROOM, FULL, NOT_FOOD }

    /** Los recipientes propios que también se sirven vacíos. */
    private static final Set<String> VESSELS = Set.of("plate", "cup", "glass", "tray_large");
    /** Con el botón apretado, el cliente repite el clic: ni se come lo que se acaba de servir ni se recoge lo que se acaba de comer. */
    private static final int PAUSE = 10;
    /** Comer juntos: cuántos, y a qué distancia del banquete. */
    private static final int COMPANY = 3;
    private static final double NEAR = 8;
    /** Dónde se mide una mesa: el centro del plato y su borde. */
    private static final double[] EDGES = {0.15, 0.35, 0.65, 0.85};

    private final ServedDisplays displays;
    private final Supplier<ServedRules> rules;
    private final Function<ItemStack, Meal> meals;
    private final Protect canPlace;
    private final BiPredicate<Player, Block> canBreak;
    private final BiPredicate<Player, ItemStack> consumes;
    private final Portions portions;
    private final LangManager lang;
    private final IntSupplier clock;
    private final Map<Player, Touch> touched = new WeakHashMap<>();
    private final Map<Player, Integer> served = new WeakHashMap<>();

    /** El último plato que pulsó alguien, y cuándo. */
    private record Touch(UUID dish, int tick) { }

    /** Si ese jugador puede poner ese ítem ahí. */
    public interface Protect {
        boolean allows(Player player, Block block, ItemStack item);
    }

    /** El estado de un banquete en su ítem. */
    public interface Portions {
        Optional<Feast> of(ItemStack item);

        ItemStack with(ItemStack item, Feast feast);

        /** El mismo, comido en compañía. */
        ItemStack shared(ItemStack item);
    }

    /**
     * @param meals    lo que da un ítem al comerlo, o null
     * @param consumes avisa a los demás de que lo come, como de la mano; false si alguno lo cancela
     * @param clock    el tick del servidor: la hora de cada mundo es distinta
     */
    public ServedService(ServedDisplays displays, Supplier<ServedRules> rules, Function<ItemStack, Meal> meals, Protect canPlace,
            BiPredicate<Player, Block> canBreak, BiPredicate<Player, ItemStack> consumes, Portions portions, LangManager lang, IntSupplier clock) {
        this.displays = displays;
        this.rules = rules;
        this.meals = meals;
        this.canPlace = canPlace;
        this.canBreak = canBreak;
        this.consumes = consumes;
        this.portions = portions;
        this.lang = lang;
        this.clock = clock;
    }

    /** Sirve uno de los que lleva en la mano, mirando hacia él. */
    public Result serve(Player player, Block support, ItemStack hand) {
        Result result = place(player, support, hand);
        if (result == Result.OK || result == Result.DENIED || result == Result.FULL) {
            served.put(player, clock.getAsInt());
        }
        return result;
    }

    /** Si ese jugador acaba de servir, o de intentarlo, con el clic que aún se está atendiendo. */
    boolean serving(Player player) {
        Integer tick = served.get(player);
        return tick != null && clock.getAsInt() - tick <= 1;
    }

    private Result place(Player player, Block support, ItemStack hand) {
        String id = CookingItems.id(hand).orElse(null);
        if (!rules.get().enabled() || id == null || !VESSELS.contains(id) && meals.apply(hand) == null || !builds(player)) {
            return Result.NOT_FOOD;
        }
        OptionalDouble height = surface(support);
        if (height.isEmpty() || covered(support) || !ServedDisplays.on(support).isEmpty()) {
            return Result.NO_ROOM;
        }
        if (!player.hasPermission("rpgcooking.use") || !canPlace.allows(player, support.getRelative(BlockFace.UP), hand)) {
            lang.send(player, "served.denied");
            return Result.DENIED;
        }
        int limit = rules.get().perChunk();
        if (Arrays.stream(support.getChunk().getEntities()).filter(ServedDisplays::isDish).count() >= limit) {
            lang.send(player, "served.full", "max", limit);
            return Result.FULL;
        }
        ItemStack one = hand.clone();
        one.setAmount(1);
        float yaw = Math.round(player.getLocation().getYaw() / 90) * 90f;
        Interaction dish = displays.spawn(support, height.getAsDouble(), yaw, one).orElse(null);
        if (dish == null) {
            return Result.NO_ROOM;
        }
        touch(player, dish);
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        sound(player, "block.decorated_pot.place");
        return Result.OK;
    }

    /** Si es un banquete: se sirve de pie, porque de la mano no se come. */
    boolean feast(ItemStack item) {
        return rules.get().enabled() && portions.of(item).isPresent();
    }

    void hint(Player player) {
        player.sendActionBar(lang.component("served.feast"));
    }

    /** Se lo come, o recoge el recipiente si ya está vacío. De un banquete, su porción. */
    public boolean eat(Player player, Interaction dish) {
        ItemStack item = displays.item(dish).orElse(null);
        if (item == null || player.getGameMode() == GameMode.SPECTATOR || held(player, dish)) {
            return false;
        }
        Meal meal = meals.apply(item);
        if (meal == null) {
            return take(player, dish);
        }
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        if (!rules.get().anyoneEats() && !canBreak.test(player, ServedDisplays.support(dish))) {
            lang.send(player, "served.denied");
            return false;
        }
        if (player.getFoodLevel() >= 20 && !meal.always() && !creative) {
            lang.send(player, "served.not_hungry");
            return false;
        }
        Feast feast = portions.of(item).orElse(null);
        if (feast != null && !creative && feast.guests().contains(player.getUniqueId())) {
            lang.send(player, "served.already", "left", feast.left());
            return false;
        }
        if (!consumes.test(player, feast != null && company(dish) ? portions.shared(item) : item.clone()) || !dish.isValid()) {
            return false;
        }
        touch(player, dish);
        if (!creative) {
            if (feast != null && feast.left() > 1) {
                displays.change(dish, portions.with(item, feast.serve(player.getUniqueId())));
            } else if (meal.vessel() == null) {
                displays.remove(dish);
            } else {
                displays.change(dish, meal.vessel());
            }
        }
        int food = Math.min(20, player.getFoodLevel() + meal.hunger());
        player.setFoodLevel(food);
        player.setSaturation(Math.min(food, player.getSaturation() + meal.saturation()));
        sound(player, meal.always() && feast == null ? "entity.generic.drink" : "entity.generic.eat");
        return true;
    }

    private static boolean company(Interaction dish) {
        return dish.getWorld().getPlayers().stream().filter(p -> p.getGameMode() != GameMode.SPECTATOR
                && p.getLocation().distanceSquared(dish.getLocation()) <= NEAR * NEAR).count() >= COMPANY;
    }

    private void touch(Player player, Interaction dish) {
        touched.put(player, new Touch(dish.getUniqueId(), clock.getAsInt()));
    }

    /** Si es el mismo clic, que sigue apretado. Cada repetición alarga la espera hasta que lo suelte. */
    private boolean held(Player player, Interaction dish) {
        Touch last = touched.get(player);
        if (last == null || !last.dish().equals(dish.getUniqueId()) || clock.getAsInt() - last.tick() >= PAUSE) {
            return false;
        }
        touch(player, dish);
        return true;
    }

    public boolean take(Player player, Interaction dish) {
        ItemStack item = displays.item(dish).orElse(null);
        if (item == null || !builds(player)) {
            return false;
        }
        if (!canBreak.test(player, ServedDisplays.support(dish))) {
            lang.send(player, "served.denied");
            return false;
        }
        displays.remove(dish);
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.getInventory().addItem(item).values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        }
        sound(player, "entity.item.pickup");
        return true;
    }

    /** Suelta los platos que ese bloque ya no sostiene. */
    public void check(Block support) {
        for (Interaction dish : ServedDisplays.on(support)) {
            check(dish);
        }
    }

    private void check(Interaction dish) {
        ItemStack item = displays.item(dish).orElse(null);
        Block support = ServedDisplays.support(dish);
        OptionalDouble height = surface(support);
        if (item != null && (height.isEmpty() || covered(support)
                || Math.abs(support.getY() + height.getAsDouble() - dish.getLocation().getY()) > 0.05)) {
            displays.remove(dish);
            dish.getWorld().dropItemNaturally(dish.getLocation(), item);
        }
    }

    /** Con las entidades de un chunk ya cargadas. */
    public void load(Collection<? extends Entity> entities) {
        displays.reconcile(entities);
        for (Entity entity : entities) {
            if (entity.isValid() && ServedDisplays.isDish(entity)) {
                check((Interaction) entity);
            }
        }
    }

    /** Alguien quitó la entidad por su cuenta, como con un {@code /kill}: su dibujo se va con ella. */
    void gone(Entity entity) {
        if (ServedDisplays.isDish(entity)) {
            displays.removeDrawing(entity);
        }
    }

    /** Repone lo que falte, si el plato sigue ahí. */
    void redraw(Interaction dish) {
        displays.draw(dish);
    }

    private static boolean builds(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.CREATIVE;
    }

    /**
     * La altura a la que se apoya un plato: el centro tiene que ser llano y nada alrededor puede asomar por encima. No se usa
     * BlockSupport: una losa de abajo no sostiene nada para Minecraft, y como mesa sirve.
     */
    static OptionalDouble surface(Block block) {
        Collection<BoundingBox> boxes = block.getCollisionShape().getBoundingBoxes();
        double height = height(boxes, 0.5, 0.5);
        for (double x : EDGES) {
            for (double z : EDGES) {
                boolean center = x > 0.3 && x < 0.7 && z > 0.3 && z < 0.7;
                double here = height(boxes, x, z);
                if (here > height || center && here < height) {
                    return OptionalDouble.empty();
                }
            }
        }
        return height == 0 ? OptionalDouble.empty() : OptionalDouble.of(Math.min(1, height)); // una valla mide 1,5
    }

    private static double height(Collection<BoundingBox> boxes, double x, double z) {
        return boxes.stream().filter(b -> b.getMinX() <= x && b.getMaxX() >= x && b.getMinZ() <= z && b.getMaxZ() >= z)
                .mapToDouble(BoundingBox::getMaxY).max().orElse(0);
    }

    private static boolean covered(Block support) {
        Block above = support.getRelative(BlockFace.UP);
        return !above.isReplaceable() || above.isLiquid();
    }

    private static void sound(Player player, String sound) {
        player.getWorld().playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 0.6f, 1);
    }
}
