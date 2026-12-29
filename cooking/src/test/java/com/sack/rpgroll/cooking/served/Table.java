package com.sack.rpgroll.cooking.served;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Feast;
import com.sack.rpgroll.cooking.item.Look;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.VoxelShape;

import java.util.ArrayList;
import java.util.stream.Collectors;
import java.util.WeakHashMap;
import java.util.UUID;
import java.util.Set;
import java.util.Optional;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Una mesa con sus entidades de mentira, que nacen, llevan pasajeros, guardan datos y mueren. */
final class Table {

    private static final Map<ItemStack, Feast> FEASTS = new WeakHashMap<>();

    final World world = new World();
    final List<Entity> entities = new ArrayList<>();
    final List<String> eaten = new ArrayList<>();
    final LangManager lang = mock(LangManager.class);
    final Block table = world.block(0, 64, 0);
    ServedRules rules = new ServedRules(true, true, 48);
    int tick = 1000;
    boolean mine = true;
    boolean cancelMeal;
    int shared;
    final ServedDisplays displays = new ServedDisplays(item -> new Look(item, true),
            item -> (Live.ref(item) + of(item).map(f -> " " + f.portions() + " " + f.left() + " " + String.join(",", f.guests().stream()
                    .map(Object::toString).toList())).orElse("")).getBytes(), Table::read);
    final ServedService service = new ServedService(displays, () -> rules, Table::meal, (p, b, i) -> mine, (p, b) -> mine, (p, item) -> {
        if (!cancelMeal) {
            eaten.add(Live.ref(item).id());
        }
        return !cancelMeal;
    }, new ServedService.Portions() {
        @Override
        public Optional<Feast> of(ItemStack item) {
            return Table.of(item);
        }

        @Override
        public ItemStack with(ItemStack item, Feast feast) {
            return feast(Live.ref(item).id(), feast);
        }

        @Override
        public ItemStack shared(ItemStack item) {
            shared++;
            return item;
        }
    }, lang, () -> tick);

    Table() {
        top(table, 1);
        air(world.block(0, 65, 0));
        when(world.chunk.getEntities()).thenAnswer(i -> entities.toArray(Entity[]::new));
        when(world.world.spawn(any(Location.class), any(Class.class), any(Consumer.class))).thenAnswer(i -> {
            Entity made = entity(i.getArgument(1), i.<Location>getArgument(0));
            i.<Consumer<Entity>>getArgument(2).accept(made);
            return made;
        });
        when(world.world.getBlockAt(any(Location.class))).thenAnswer(i -> {
            Location at = i.getArgument(0);
            return world.block(at.getBlockX(), at.getBlockY(), at.getBlockZ());
        });
        when(world.world.getNearbyEntities(any(BoundingBox.class), any())).thenAnswer(i -> entities.stream()
                .filter(e -> i.<BoundingBox>getArgument(0).contains(e.getLocation().toVector()))
                .filter(i.<Predicate<Entity>>getArgument(1)).toList());
    }

    /** Un banquete que va así. */
    static ItemStack feast(String id, Feast feast) {
        ItemStack item = Live.stack(ItemRef.own(id), 1);
        FEASTS.put(item, feast);
        when(item.clone()).thenAnswer(i -> feast(id, feast));
        return item;
    }

    static Optional<Feast> of(ItemStack item) {
        return Optional.ofNullable(FEASTS.get(item));
    }

    private static ItemStack read(byte[] bytes) {
        String[] parts = new String(bytes).split(" ", -1);
        if (parts.length == 1) {
            return Live.stack(ItemRef.parse(parts[0]), 1);
        }
        Set<UUID> guests = Arrays.stream(parts[3].split(",")).filter(g -> !g.isEmpty()).map(UUID::fromString).collect(Collectors.toSet());
        return feast(ItemRef.parse(parts[0]).id(), new Feast(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), guests));
    }

    /** Un bloque macizo hasta esa altura; 0, nada. */
    static void top(Block block, double height) {
        VoxelShape shape = mock(VoxelShape.class);
        when(shape.getBoundingBoxes()).thenReturn(height == 0 ? List.of() : List.of(new BoundingBox(0, 0, 0, 1, height, 1)));
        when(block.getCollisionShape()).thenReturn(shape);
        when(block.isReplaceable()).thenReturn(height == 0);
    }

    /** Un bloque de esas cajas: {x0, y0, z0, x1, y1, z1}. */
    static void boxes(Block block, double[]... boxes) {
        top(block, 1);
        when(block.getCollisionShape().getBoundingBoxes()).thenReturn(java.util.Arrays.stream(boxes)
                .map(b -> new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5])).toList());
    }

    static void air(Block block) {
        top(block, 0);
    }

    static Meal meal(ItemStack item) {
        CookItem def = CookingItems.id(item).flatMap(Bundled.get()::item).filter(d -> d.kind().edible()).orElse(null);
        if (def == null) {
            return null;
        }
        int hunger = new Effort(Bundled.get()).hunger(def.ref());
        return new Meal(hunger, hunger * Effort.SATURATION, def.kind() != ItemKind.FOOD, def.vessel() == null ? null : Live.stack(def.vessel(), 1));
    }

    Entity entity(Class<? extends Entity> type, Location at) {
        Entity entity = mock(type);
        Map<Object, Object> data = new HashMap<>();
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.has(any(), any())).thenAnswer(i -> data.containsKey(i.getArgument(0)));
        when(pdc.get(any(), any(PersistentDataType.class))).thenAnswer(i -> data.get(i.getArgument(0)));
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(PersistentDataType.class), any());
        when(entity.getPersistentDataContainer()).thenReturn(pdc);
        when(entity.getLocation()).thenAnswer(i -> at.clone());
        when(entity.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
        when(entity.getWorld()).thenReturn(world.world);
        when(entity.isValid()).thenAnswer(i -> entities.contains(entity));
        List<Entity> riders = new ArrayList<>();
        when(entity.getPassengers()).thenAnswer(i -> List.copyOf(riders));
        when(entity.addPassenger(any())).thenAnswer(i -> {
            Entity rider = i.getArgument(0);
            when(rider.getVehicle()).thenAnswer(x -> entities.contains(entity) ? entity : null);
            return riders.add(rider);
        });
        doAnswer(i -> {
            entities.remove(entity);
            return null;
        }).when(entity).remove();
        entities.add(entity);
        return entity;
    }

    /** Un jugador con esa mochila que se cansa y se llena. */
    Player player(int food, ItemStack... slots) {
        Player player = world.player(Live.inventory(slots));
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        int[] level = {food};
        float[] saturation = {0};
        when(player.getFoodLevel()).thenAnswer(i -> level[0]);
        doAnswer(i -> level[0] = i.getArgument(0)).when(player).setFoodLevel(anyInt());
        when(player.getSaturation()).thenAnswer(i -> saturation[0]);
        doAnswer(i -> saturation[0] = i.getArgument(0)).when(player).setSaturation(anyFloat());
        return player;
    }

    List<Interaction> dishes() {
        return entities.stream().filter(Interaction.class::isInstance).map(Interaction.class::cast).toList();
    }

    List<ItemDisplay> drawings() {
        return entities.stream().filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast).toList();
    }

    /** Lo servido en la mesa, o «nada». */
    String served() {
        return dishes().isEmpty() ? "nada" : displays.item(dishes().getFirst()).map(i -> Live.ref(i).id()).orElse("?");
    }

    Interaction serve(String id) {
        service.serve(player(10), table, Live.stack(ItemRef.own(id), 1));
        return dishes().getFirst();
    }
}
