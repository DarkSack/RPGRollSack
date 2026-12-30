package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.registry.Fixture;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.sack.rpgroll.cooking.model.ItemRef.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** Una cocina de varias estaciones que se tocan: de dónde saca, quién la abre y los pedidos en cadena. */
class ConnectedKitchenTest {

    private static final ItemRef WHEAT = ItemRef.parse("minecraft:wheat");
    private final World world = new World();
    private final PlayerInventory bag = Live.inventory(new ItemStack[36]);
    private Player cook;
    private Station pantry;

    @BeforeEach
    void setUp() {
        world.content = Bundled.get();
        cook = person(bag);
        pantry = put(StationKind.PANTRY, 0, 64, 0);
    }

    /** Uno que no administra. */
    private Player person(PlayerInventory inventory) {
        Player player = world.player(inventory);
        when(player.hasPermission("rpgcooking.admin")).thenReturn(false);
        return player;
    }

    private Station put(StationKind kind, int x, int y, int z) {
        return world.service.place(cook, world.block(x, y, z), kind);
    }

    private Recipe recipe(String id) {
        return world.content.recipe(id).orElseThrow();
    }

    /** En la despensa o, si no cabe, en otra debajo. */
    private void fill(ItemRef ref, int amount) {
        for (int left = amount; left > 0; left -= 64) {
            ItemStack item = Live.stack(ref, Math.min(64, left));
            for (int y = 64; item != null; y--) {
                Station shelf = world.service.at(world.block(0, y, 0)).orElse(null);
                if (shelf == null) {
                    shelf = put(StationKind.PANTRY, 0, y, 0);
                }
                item = shelf.state().kind() == StationKind.PANTRY ? StationLogic.put(shelf.state(), item, world.service.env(pantry)) : item;
            }
        }
    }

    private static Map<ItemRef, Integer> inside(Station station) {
        return Live.count(station.state().outputs().toArray(ItemStack[]::new));
    }

    /** Todo lo que hay en el mundo, esté donde esté. */
    private Map<ItemRef, Integer> everything() {
        Map<ItemRef, Integer> out = new HashMap<>(Live.count(bag.getStorageContents()));
        for (Station s : world.repository.loaded()) {
            inside(s).forEach((k, v) -> out.merge(k, v, Integer::sum));
            s.state().chains().forEach(c -> Live.count(c.pool().toArray(ItemStack[]::new)).forEach((k, v) -> out.merge(k, v, Integer::sum)));
            s.state().queue().forEach(o -> Live.count(o.items().toArray(ItemStack[]::new)).forEach((k, v) -> out.merge(k, v, Integer::sum)));
            if (s.state().running() != null) {
                Live.count(s.state().running().spent().toArray(ItemStack[]::new)).forEach((k, v) -> out.merge(k, v, Integer::sum));
            }
        }
        Live.count(world.dropped.toArray(ItemStack[]::new)).forEach((k, v) -> out.merge(k, v, Integer::sum));
        return out;
    }

    @Test
    void onlyWhatTouchesIsTheSameKitchen() {
        Station mill = put(StationKind.MILL, 1, 64, 0);
        put(StationKind.OVEN, 2, 65, 0); // en diagonal
        put(StationKind.TABLE, 0, 65, 0); // del comedor
        put(StationKind.PLANTER, 0, 64, 1); // y del huerto
        assertEquals(List.of(pantry, mill), world.service.connected(pantry));
        put(StationKind.COUNTER, 1, 65, 0);
        assertEquals(4, world.service.connected(pantry).size());
        for (int i = 0; i < 80; i++) {
            put(StationKind.COUNTER, i % 14, 66 + i / 14, 0);
        }
        assertEquals(StationService.CONNECTED, world.service.connected(pantry).size());
    }

    @Test
    void cooksWithThePantryAfterTheBag() {
        Station mill = put(StationKind.MILL, 1, 64, 0);
        bag.setItem(0, Live.stack(WHEAT, 3));
        fill(WHEAT, 5);
        assertEquals(Map.of(WHEAT, 8), world.service.stock(cook, mill));
        assertEquals(2, world.service.enqueue(cook, mill, recipe("flour"), 2));
        assertEquals(Map.of(), Live.count(bag.getStorageContents()));
        assertEquals(Map.of(WHEAT, 4), inside(pantry));
    }

    @Test
    void theOwnerDecidesWhoOpensIt() {
        Station mill = put(StationKind.MILL, 1, 64, 0);
        fill(WHEAT, 5);
        Player guest = person(Live.inventory(new ItemStack[36]));
        assertFalse(world.service.allowed(guest, pantry));
        assertEquals(Map.of(), world.service.stock(guest, mill), "no ve lo que hay en una ajena");
        assertFalse(world.service.access(guest, pantry, StationState.Access.PUBLIC));

        assertTrue(world.service.access(cook, pantry, StationState.Access.TRUSTED));
        assertFalse(world.service.allowed(guest, pantry));
        assertTrue(world.service.trust(cook, pantry, guest.getUniqueId(), "Ana"));
        assertTrue(world.service.allowed(guest, pantry));
        assertFalse(world.service.trust(guest, pantry, UUID.randomUUID(), "Otro"), "un invitado no invita");
        world.restart();
        pantry = world.service.at(pantry.block()).orElseThrow();
        assertTrue(world.service.allowed(guest, pantry));
        assertEquals("Ana", pantry.state().trusted().get(guest.getUniqueId()));

        world.service.access(cook, pantry, StationState.Access.PUBLIC);
        assertTrue(world.service.allowed(person(Live.inventory(new ItemStack[36])), pantry));
        world.protectedLand = true;
        assertFalse(world.service.allowed(cook, pantry), "la protección del terreno manda siempre");
    }

    @Test
    void keepsOnlyKitchenThings() {
        bag.setItem(0, Live.stack(own("flour"), 40));
        bag.setItem(1, Live.stack(ItemRef.parse("minecraft:diamond_sword"), 1));
        bag.setItem(2, Live.stack(ItemRef.parse("minecraft:coal"), 9));
        assertTrue(world.service.store(cook, pantry, 0));
        assertFalse(world.service.store(cook, pantry, 1));
        assertTrue(world.service.store(cook, pantry, 2));
        assertEquals(Map.of(own("flour"), 40, ItemRef.parse("minecraft:coal"), 9), inside(pantry));
        assertEquals(1, bag.getItem(1).getAmount());
        assertTrue(world.service.take(cook, pantry, 0, pantry.state().revision()));
        assertEquals(40, bag.getItem(0).getAmount());
    }

    /** Todas las estaciones en dos filas, con la despensa y el fregadero. */
    private void wholeKitchen() {
        int i = 1;
        for (StationKind kind : StationKind.values()) {
            if (kind.cooks() || kind == StationKind.SINK) {
                put(kind, i % 8, 64 + i / 8, 0);
                i++;
            }
        }
        assertEquals(i, world.service.connected(pantry).size());
    }

    /** Lo crudo de un plato, el combustible, la leche y un utensilio de cada tipo. */
    private void stockFor(Recipe dish, int batches) {
        ChainService.Plan plan = world.chains.plan(cook, pantry, dish, batches);
        plan.plan().missing().forEach(m -> {
            ItemRef ref = m.part().options().getFirst();
            for (int left = m.amount(); left > 0; left -= 64) {
                fill(ref, Math.min(64, left));
            }
        });
        plan.utensils().forEach(u -> fill(world.content.items().stream().filter(x -> u.equals(x.utensil())).findFirst().orElseThrow().ref(), 1));
        fill(ItemRef.parse("minecraft:coal"), 16);
        for (int m = 0; m < plan.plan().steps().stream().mapToInt(s -> Math.ceilDiv(s.recipe().milk() * s.batches(), 3)).sum(); m++) {
            fill(ItemRef.parse("minecraft:milk_bucket"), 1);
        }
    }

    /** Por qué no acaba, para el mensaje de la prueba. */
    private String stuck() {
        return pantry.state().chains().stream().map(c -> world.chains.progress(pantry, c) + " aparte " + c.pool()).toList() + " despensa " + inside(pantry);
    }

    private void untilDone(int limit) {
        for (int i = 0; i < limit && world.ended.isEmpty(); i++) {
            world.time += 200; // de una vez: el avance no depende de los pasos
            world.service.tick();
            world.chains.tick();
        }
    }

    /** Cada plato del juego, de lo crudo a la despensa y sin que nadie toque nada. */
    @Test
    void everyDishComesOutOfTheKitchen() {
        for (Recipe dish : Bundled.get().recipes()) {
            ConnectedKitchenTest one = new ConnectedKitchenTest();
            World fresh = one.world;
            one.setUp();
            one.wholeKitchen();
            one.stockFor(dish, 1);
            assertEquals(ChainService.Result.OK, fresh.chains.start(one.cook, one.pantry, dish, 1),
                    () -> dish.id() + " " + fresh.chains.plan(one.cook, one.pantry, dish, 1).plan().missing() + " en " + fresh.service.stock(one.cook, one.pantry));
            one.untilDone(2000);
            assertEquals(List.of(dish.id() + " DONE"), fresh.ended, () -> dish.id() + one.stuck());
            assertTrue(inside(one.pantry).getOrDefault(dish.output(), 0) >= dish.amount(), dish.id() + ": " + inside(one.pantry));
            assertTrue(one.pantry.state().chains().stream().allMatch(Chain::closing), dish.id()); // si algo no cabe, espera
            fresh.repository.loaded().stream().filter(s -> s.state().kind() != StationKind.PANTRY).forEach(s ->
                    assertEquals(Map.of(), inside(s), dish.id() + ": quedó algo en " + s.state().kind()));
        }
    }

    private void loaf(int batches) {
        wholeKitchen();
        stockFor(recipe("loaf"), batches);
        assertEquals(ChainService.Result.OK, world.chains.start(cook, pantry, recipe("loaf"), batches));
    }

    /** Lo apartado ya no está para nadie más, y sin lo necesario no se aparta nada. */
    @Test
    void twoOrdersNeverCountOnTheSame() {
        loaf(2);
        Map<ItemRef, Integer> left = inside(pantry);
        assertEquals(ChainService.Result.NOT_ENOUGH, world.chains.start(cook, pantry, recipe("loaf"), 1));
        assertEquals(left, inside(pantry));
        assertEquals(1, pantry.state().chains().size());
    }

    /** Apagar y encender en cualquier momento: acaba igual y no aparece ni falta nada. */
    @Test
    void survivesARestartAtAnyPoint() {
        loaf(2);
        for (int i = 0; i < 3000 && world.ended.isEmpty(); i++) {
            world.run(100);
            world.restart();
            pantry = world.service.at(pantry.block()).orElseThrow();
        }
        assertEquals(List.of("loaf DONE"), world.ended);
        assertEquals(2 * recipe("loaf").amount(), inside(pantry).get(own("loaf")));
        assertTrue(world.dropped.isEmpty());
    }

    /** Romper una estación con tandas suyas las devuelve al pedido, que sigue en otra igual. */
    @Test
    void aBrokenStationGivesItsBatchesBack() {
        loaf(3);
        Station mill = world.repository.loaded().stream().filter(s -> s.state().kind() == StationKind.MILL).findFirst().orElseThrow();
        assertTrue(mill.state().running() != null || !mill.state().queue().isEmpty());
        Map<ItemRef, Integer> before = everything();
        assertTrue(world.service.breakAt(mill, false));
        assertEquals(before, everything());
        assertEquals(List.of(), world.dropped);
        world.run(400);
        assertTrue(world.ended.isEmpty(), "sin molino, espera");
        world.service.place(cook, mill.block(), StationKind.MILL);
        untilDone(2000);
        assertEquals(List.of("loaf DONE"), world.ended);
        assertEquals(3 * recipe("loaf").amount(), inside(pantry).get(own("loaf")));
    }

    @Test
    void cancellingGivesBackWhatWasNotSpent() {
        wholeKitchen();
        stockFor(recipe("loaf"), 3);
        Map<ItemRef, Integer> before = everything();
        world.chains.start(cook, pantry, recipe("loaf"), 3);
        assertEquals(before, everything());
        Player other = person(Live.inventory(new ItemStack[36]));
        UUID id = pantry.state().chains().getFirst().id();
        assertFalse(world.chains.cancel(other, pantry, id));
        assertTrue(world.chains.cancel(cook, pantry, id));
        assertEquals(before, everything());
        assertTrue(pantry.state().chains().isEmpty());
        world.repository.loaded().forEach(s -> assertTrue(s.state().queue().isEmpty(), s.state().kind().id()));
        world.run(4000);
        world.repository.loaded().forEach(s -> assertEquals(null, s.state().running()));
        assertFalse(world.chains.cancel(cook, pantry, id), "dos clics no devuelven dos veces");
    }

    /** Romper la despensa suelta lo guardado y lo apartado; lo que está al fuego acaba en su estación. */
    @Test
    void breakingThePantryDropsWhatItHeld() {
        loaf(2);
        Map<ItemRef, Integer> before = everything();
        assertTrue(world.service.breakAt(pantry, false));
        assertEquals(before, everything());
        world.run(4000);
        assertTrue(world.repository.loaded().stream().anyMatch(s -> !inside(s).isEmpty()));
        assertTrue(world.repository.loaded().stream().allMatch(s -> s.state().running() == null));
    }

    /** Sin sitio en la despensa el pedido espera con lo suyo, y se puede recoger a mano. */
    @Test
    void waitsForRoom() {
        loaf(1);
        Chain<ItemStack> chain = pantry.state().chains().getFirst();
        for (int n = 0; n < 2000 && !chain.closing(); n++) {
            for (int i = 0; i < 27; i++) {
                if (pantry.state().outputs().get(i) == null) {
                    pantry.state().output(i, Live.stack(ItemRef.parse("minecraft:milk_bucket"), 1));
                }
            }
            world.time += 200;
            world.service.tick();
            world.chains.tick();
        }
        assertTrue(chain.closing(), this::stuck);
        world.run(400);
        assertTrue(Live.count(chain.pool().toArray(ItemStack[]::new)).containsKey(own("loaf")));
        assertTrue(world.chains.cancel(cook, pantry, chain.id()));
        assertTrue(Live.count(bag.getStorageContents()).containsKey(own("loaf")));
        assertTrue(pantry.state().chains().isEmpty());
    }

    /** Una recarga que quita una receta de la cadena no se queda con los ingredientes. */
    @Test
    void aRemovedRecipeEndsTheOrder(@TempDir Path folder) throws Exception {
        loaf(2);
        Map<ItemRef, Integer> before = everything();
        world.content = Fixture.load(folder, "ingredients/bran.yml", "bran: {kind: raw, name: {es: Salvado}, fallback: WHEAT}");
        untilDone(200);
        assertEquals(List.of("loaf BROKEN"), world.ended);
        assertTrue(pantry.state().chains().isEmpty());
        assertTrue(before.keySet().stream().anyMatch(inside(pantry)::containsKey));
    }

    /** Los demás pedidos de una estación no los toca nadie, y el de la cadena no se cancela desde ella. */
    @Test
    void sharesTheQueue() {
        loaf(4);
        Station mill = world.repository.loaded().stream().filter(s -> s.state().kind() == StationKind.MILL).findFirst().orElseThrow();
        assertTrue(mill.state().queue().size() <= 2);
        assertFalse(world.service.cancel(cook, mill, 0));
        bag.setItem(0, Live.stack(WHEAT, 2));
        assertEquals(1, world.service.enqueue(cook, mill, recipe("flour"), 1));
        assertTrue(world.service.cancel(cook, mill, mill.state().queue().size() - 1));
        assertEquals(2, bag.getItem(0).getAmount());
    }

    /** Un almacén de otro plugin con más de una pila en un hueco. */
    private static final class Cupboard implements com.sack.rpgroll.common.block.ItemContainer {
        private final org.bukkit.block.Block at;
        private long wheat;
        private boolean open = true;

        private Cupboard(org.bukkit.block.Block at, long wheat) {
            this.at = at;
            this.wheat = wheat;
        }

        public org.bukkit.block.Block anchor() {
            return at;
        }

        public List<org.bukkit.block.Block> cells() {
            return List.of(at);
        }

        public int slots() {
            return 1;
        }

        public ItemStack item(int slot) {
            return Live.stack(WHEAT, 1);
        }

        public long amount(int slot) {
            return wheat;
        }

        public boolean may(Player player) {
            return open;
        }

        public int insert(ItemStack stack, boolean simulate) {
            return 0;
        }

        public int take(int slot, int amount) {
            wheat -= amount;
            return amount;
        }
    }

    /** Un mueble con almacén pegado a la cocina: se saca de él lo justo, si puede abrirlo. */
    @Test
    void takesFromTheFurnitureThatTouchesIt() {
        Station mill = put(StationKind.MILL, 1, 64, 0);
        Cupboard cupboard = new Cupboard(world.block(2, 64, 0), 300);
        world.service.containers(b -> b.equals(cupboard.at) ? java.util.Optional.of(cupboard) : java.util.Optional.empty());
        cupboard.open = false;
        assertEquals(0, world.service.enqueue(cook, mill, recipe("flour"), 2));
        cupboard.open = true;
        assertEquals(300, world.service.stock(cook, pantry).get(WHEAT));
        bag.setItem(0, Live.stack(WHEAT, 1));
        assertEquals(2, world.service.enqueue(cook, mill, recipe("flour"), 2));
        assertEquals(300 - 3, cupboard.wheat, "dos por tanda, y la mochila va primero");
        assertEquals(null, bag.getItem(0));
        Larder larder = world.service.larder(cook, pantry);
        List<ItemStack> many = larder.take(List.of(Map.of(WHEAT, 150))).getFirst();
        assertEquals(List.of(64, 64, 22), many.stream().map(ItemStack::getAmount).toList());
    }

    /** Unos cajones, con la cantidad de trigo de cada uno, vistos desde uno de ellos o desde su controlador. */
    private record Drawers(org.bukkit.block.Block at, long[] wheat, int from, int slots) implements com.sack.rpgroll.common.block.ItemContainer {

        public org.bukkit.block.Block anchor() {
            return at;
        }

        public List<org.bukkit.block.Block> cells() {
            return List.of(at);
        }

        public ItemStack item(int slot) {
            return Live.stack(WHEAT, 1);
        }

        public long amount(int slot) {
            return wheat[from + slot];
        }

        public boolean may(Player player) {
            return true;
        }

        public int insert(ItemStack stack, boolean simulate) {
            for (int i = from; i < from + slots; i++) { // como los de verdad: vacío, ya no es de nada
                if (wheat[i] > 0) {
                    wheat[i] += stack.getAmount();
                    return stack.getAmount();
                }
            }
            return 0;
        }

        public int take(int slot, int amount) {
            int out = (int) Math.min(amount, wheat[from + slot]);
            wheat[from + slot] -= out;
            return out;
        }
    }

    /** Con el cajón y su controlador pegados se ve dos veces lo mismo, pero solo se saca lo que hay. */
    @Test
    void aDrawerAndItsControllerAreNotTwice() {
        Station mill = put(StationKind.MILL, 1, 64, 0);
        long[] wheat = {4, 4};
        Drawers drawer = new Drawers(world.block(0, 65, 0), wheat, 0, 1);
        Drawers controller = new Drawers(world.block(1, 65, 0), wheat, 0, 2);
        world.service.containers(b -> java.util.stream.Stream.of(drawer, controller).filter(d -> d.at().equals(b))
                .map(d -> (com.sack.rpgroll.common.block.ItemContainer) d).findFirst());
        assertEquals(ChainService.Result.NOT_ENOUGH, world.chains.start(cook, pantry, recipe("flour"), 5));
        assertEquals(8, wheat[0] + wheat[1] + Live.count(bag.getStorageContents()).getOrDefault(WHEAT, 0), "rechazado, no se pierde nada");
        assertTrue(pantry.state().chains().isEmpty());
        assertEquals(4, world.service.enqueue(cook, mill, recipe("flour"), 16));
        assertEquals(0, wheat[0] + wheat[1]);
        assertEquals(8, mill.state().queue().stream().flatMap(o -> o.items().stream()).mapToInt(ItemStack::getAmount).sum()
                + (mill.state().running() == null ? 0 : mill.state().running().spent().stream().mapToInt(ItemStack::getAmount).sum()));
        wheat[1] = 4;
        assertEquals(ChainService.Result.OK, world.chains.start(cook, pantry, recipe("flour"), 2));
        assertEquals(0, wheat[0] + wheat[1]);
    }
}
