package com.sack.rpgroll.cooking.served;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.item.Feast;
import com.sack.rpgroll.cooking.served.ServedService.Result;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServedServiceTest {

    private final Table t = new Table();

    @Test
    void serveAndEat() {
        ItemStack hand = Live.stack(own("cake"), 3);
        assertEquals(Result.OK, t.service.serve(t.player(10), t.table, hand));
        assertEquals(2, hand.getAmount());
        assertEquals("cake", t.served());
        assertEquals(65, t.dishes().getFirst().getLocation().getY());
        assertEquals(1, t.drawings().size());

        Player guest = t.player(5);
        assertTrue(t.service.eat(guest, t.dishes().getFirst()));
        assertEquals(List.of("cake"), t.eaten);
        assertEquals("plate", t.served());
        assertTrue(guest.getFoodLevel() > 5);
    }

    @Test
    void withoutVesselItDisappears() {
        assertTrue(t.service.eat(t.player(5), t.serve("cookies")));
        assertTrue(t.entities.isEmpty());
    }

    /** Lo mismo que hace el juego al comer de la mano: suma con tope de 20, y la saturación con tope en la comida. */
    @Test
    void sameAsFromTheHand() {
        Meal cake = Table.meal(Live.stack(own("cake"), 1));
        for (int food : new int[]{0, 15, 19}) {
            Table fresh = new Table();
            Player guest = fresh.player(food);
            fresh.service.eat(guest, fresh.serve("cake"));
            int full = Math.min(20, food + cake.hunger());
            assertEquals(full, guest.getFoodLevel());
            assertEquals(Math.min(full, cake.saturation()), guest.getSaturation(), 1e-4);
        }
    }

    @Test
    void fullPlayer() {
        Player full = t.player(20);
        assertFalse(t.service.eat(full, t.serve("cake")));
        assertEquals("cake", t.served());
        verify(t.lang).send(full, "served.not_hungry");
        Table other = new Table();
        assertTrue(other.service.eat(other.player(20), other.serve("lemonade")));
        assertEquals("glass", other.served());
    }

    @Test
    void onlyOneGetsIt() {
        Interaction dish = t.serve("cookies");
        Player a = t.player(5);
        Player b = t.player(5, new ItemStack[1]);
        assertTrue(t.service.eat(a, dish));
        assertFalse(t.service.eat(b, dish));
        assertFalse(t.service.take(b, dish));
        assertEquals(1, t.eaten.size());

        Table other = new Table();
        Interaction second = other.serve("cookies");
        ItemStack[] bag = new ItemStack[1];
        assertTrue(other.service.take(other.player(5, bag), second));
        assertFalse(other.service.eat(other.player(5), second));
        assertEquals(Map.of(own("cookies"), 1), Live.count(bag));
        assertTrue(other.eaten.isEmpty());
    }

    @Test
    void protectedLand() {
        Interaction dish = t.serve("cake");
        t.mine = false;
        Player guest = t.player(5, new ItemStack[1]);
        assertFalse(t.service.take(guest, dish));
        assertEquals("cake", t.served());
        assertTrue(t.service.eat(guest, dish), "servir es invitar");
        Table other = new Table();
        other.mine = false;
        ItemStack hand = Live.stack(own("cake"), 1);
        assertEquals(Result.DENIED, other.service.serve(guest, other.table, hand));
        assertEquals(1, hand.getAmount());
        assertTrue(other.entities.isEmpty());
    }

    @Test
    void trusted() {
        Interaction dish = t.serve("cake");
        t.mine = false;
        t.rules = new ServedRules(true, false, 48);
        Player guest = t.player(5);
        assertFalse(t.service.eat(guest, dish));
        verify(t.lang).send(guest, "served.denied");
        assertEquals("cake", t.served());
    }

    @Test
    void cancelledStays() {
        Interaction dish = t.serve("cake");
        t.cancelMeal = true;
        Player guest = t.player(5);
        assertFalse(t.service.eat(guest, dish));
        assertEquals(5, guest.getFoodLevel());
        assertEquals("cake", t.served());
    }

    @Test
    void halfGone() {
        Interaction dish = t.serve("cake");
        t.entities.remove(t.drawings().getFirst());
        when(dish.getPassengers()).thenReturn(List.of());
        t.service.load(List.copyOf(t.entities));
        assertEquals(1, t.drawings().size());

        ItemDisplay loose = t.drawings().getFirst();
        t.entities.remove(dish);
        t.service.load(List.copyOf(t.entities));
        assertFalse(loose.isValid());
    }

    /** Un {@code /kill} se lleva la Interaction: su dibujo se va con ella, y lo de los demás no se toca. */
    @Test
    void killedTakesItsDrawing() {
        Interaction dish = t.serve("cake");
        Entity foreign = t.entity(ItemDisplay.class, t.table.getLocation());
        t.service.gone(dish);
        assertEquals(List.of(foreign), t.drawings());
    }

    @Test
    void unreadableIsLeftAlone() {
        Interaction dish = t.serve("cake");
        dish.getPersistentDataContainer().set(new NamespacedKey("rpgroll_cooking", "served"), PersistentDataType.BYTE_ARRAY, "::".getBytes());
        Player guest = t.player(5, new ItemStack[1]);
        assertFalse(t.service.eat(guest, dish));
        assertFalse(t.service.take(guest, dish));
        Table.air(t.table);
        t.service.load(List.copyOf(t.entities));
        assertTrue(dish.isValid());
    }

    @Test
    void takeWithFullBag() {
        assertTrue(t.service.take(t.player(5), t.serve("cake")));
        assertEquals(1, t.world.dropped.size());
        assertTrue(t.entities.isEmpty());
    }

    @Test
    void supportGone() {
        t.serve("cake");
        t.service.check(t.table);
        assertEquals("cake", t.served());
        Table.air(t.table);
        t.service.check(t.table);
        t.service.check(t.table);
        assertEquals(1, t.world.dropped.size());
        assertEquals("cake", Live.ref(t.world.dropped.getFirst()).id());
        assertTrue(t.entities.isEmpty());
    }

    @Test
    void coveredByABlock() {
        t.serve("cake");
        Table.top(t.world.block(0, 65, 0), 1);
        t.service.check(t.table);
        assertEquals(1, t.world.dropped.size());
    }

    @Test
    void whereItStands() {
        ItemStack hand = Live.stack(own("cake"), 9);
        Player player = t.player(10);
        assertEquals(Result.OK, t.service.serve(player, t.table, hand));
        assertEquals(Result.NO_ROOM, t.service.serve(player, t.table, hand), "uno por bloque");
        Block slab = t.world.block(1, 64, 0);
        Table.top(slab, 0.5);
        Table.air(t.world.block(1, 65, 0));
        assertEquals(Result.OK, t.service.serve(player, slab, hand));
        assertEquals(64.5, t.dishes().getLast().getLocation().getY());
        t.service.check(slab);
        assertEquals(2, t.dishes().size());
        Block flower = t.world.block(2, 64, 0);
        Table.air(flower);
        assertEquals(Result.NO_ROOM, t.service.serve(player, flower, hand));
        Block roofed = t.world.block(3, 64, 0);
        Table.top(roofed, 1);
        Table.top(t.world.block(3, 65, 0), 1);
        assertEquals(Result.NO_ROOM, t.service.serve(player, roofed, hand));
        assertEquals(7, hand.getAmount());
        Block fence = t.world.block(4, 64, 0);
        Table.top(fence, 1.5);
        Table.air(t.world.block(4, 65, 0));
        assertEquals(Result.OK, t.service.serve(player, fence, hand));
        assertEquals(65, t.dishes().getLast().getLocation().getY(), "una valla se ve de 1 y choca de 1,5");
    }

    /** Como los da el servidor: una escalera viene partida en cajas que ninguna cubre el centro entero. */
    @Test
    void stairsUpsideDownAreATable() {
        Block block = t.world.block(1, 64, 0);
        Table.boxes(block, new double[]{0, 0, 0, 1, 1, 0.5}, new double[]{0, 0.5, 0.5, 1, 1, 1});
        assertEquals(1, ServedService.surface(block).orElseThrow());
        Table.boxes(block, new double[]{0, 0, 0, 1, 1, 0.5}, new double[]{0, 0, 0.5, 1, 0.5, 1});
        assertTrue(ServedService.surface(block).isEmpty(), "del derecho, el plato se clavaría en el escalón");
        Table.boxes(block, new double[]{0, 0, 0, 1, 0.5, 1}, new double[]{0, 0.5, 0, 1, 1, 0.5});
        assertTrue(ServedService.surface(block).isEmpty(), "partida de la otra manera");
        Table.boxes(block, new double[]{0.45, 0, 0.45, 0.55, 1, 0.55});
        assertTrue(ServedService.surface(block).isEmpty(), "un palo no sostiene un plato");
        Table.boxes(block, new double[]{0.25, 0, 0.25, 0.75, 1.5, 0.75});
        assertEquals(1, ServedService.surface(block).orElseThrow(), "el poste de un muro sí");
    }

    @Test
    void limitPerChunk() {
        t.rules = new ServedRules(true, true, 1);
        t.serve("cake");
        Block next = t.world.block(1, 64, 0);
        Table.top(next, 1);
        Table.air(t.world.block(1, 65, 0));
        Player player = t.player(10);
        assertEquals(Result.FULL, t.service.serve(player, next, Live.stack(own("cake"), 1)));
        verify(t.lang).send(eq(player), eq("served.full"), any(Object[].class));
    }

    @Test
    void modes() {
        Player creative = t.player(20);
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);
        ItemStack hand = Live.stack(own("cake"), 1);
        assertEquals(Result.OK, t.service.serve(creative, t.table, hand));
        assertEquals(1, hand.getAmount());
        t.tick += 10;
        assertTrue(t.service.eat(creative, t.dishes().getFirst()));
        assertEquals("cake", t.served());

        Player spectator = t.player(5);
        when(spectator.getGameMode()).thenReturn(GameMode.SPECTATOR);
        assertFalse(t.service.eat(spectator, t.dishes().getFirst()));
        assertFalse(t.service.take(spectator, t.dishes().getFirst()));

        Player adventurer = t.player(5);
        when(adventurer.getGameMode()).thenReturn(GameMode.ADVENTURE);
        assertFalse(t.service.take(adventurer, t.dishes().getFirst()));
        assertTrue(t.service.eat(adventurer, t.dishes().getFirst()));
    }

    /** Con el botón apretado, el siguiente clic llega enseguida: el plato vacío se queda un momento. */
    @Test
    void theEmptyPlateIsAnotherClick() {
        ItemStack[] bag = new ItemStack[1];
        Player guest = t.player(5, bag);
        Interaction dish = t.serve("cake");
        assertTrue(t.service.eat(guest, dish));
        t.tick += 4;
        assertFalse(t.service.eat(guest, dish));
        assertEquals("plate", t.served());
        t.tick += 10;
        assertTrue(t.service.eat(guest, dish));
        assertEquals(Map.of(own("plate"), 1), Live.count(bag));
    }

    @Test
    void onlyFoodAndVessels() {
        Player player = t.player(10);
        for (String id : List.of("flour", "knife_iron", "mill")) {
            assertEquals(Result.NOT_FOOD, t.service.serve(player, t.table, Live.stack(own(id), 1)), id);
        }
        t.rules = new ServedRules(false, true, 48);
        assertEquals(Result.NOT_FOOD, t.service.serve(player, t.table, Live.stack(own("cake"), 1)));
        t.rules = new ServedRules(true, true, 48);
        assertEquals(Result.OK, t.service.serve(player, t.table, Live.stack(own("cup"), 1)));
        verify(t.lang, never()).send(any(Player.class), any());
    }

    @Test
    void rules() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        assertEquals(new ServedRules(true, true, 48), ServedRules.read(config));
        config.loadFromString("served: {enabled: false, eat: trusted, per-chunk: 9999}");
        assertEquals(new ServedRules(false, false, 256), ServedRules.read(config));
    }

    /** Con el botón apretado el cliente repite el clic cada cuatro ticks, y ya apunta a lo que acaba de servir. */
    @Test
    void holdingTheButtonOnlyServes() {
        Player host = t.player(20, new ItemStack[1]);
        t.service.serve(host, t.table, Live.stack(own("lemonade"), 1));
        Interaction dish = t.dishes().getFirst();
        for (int i = 0; i < 20; i++) {
            t.tick += 4;
            assertFalse(t.service.eat(host, dish));
        }
        assertEquals("lemonade", t.served());
        assertTrue(t.service.eat(t.player(5), dish), "otro sí puede");
        t.tick += 10;
        assertTrue(t.service.eat(host, dish), "soltar y volver a pulsar sí cuenta");
    }

    /** Cada mundo lleva su propia hora: pasar a uno más nuevo no deja sin comer. */
    @Test
    void youngerWorld() {
        Player player = t.player(5);
        assertTrue(t.service.eat(player, t.serve("cookies")));
        t.world.time = 3;
        t.tick += 40;
        assertTrue(t.service.eat(player, t.serve("cookies")));
    }

    private Interaction feast(int left, UUID... guests) {
        t.service.serve(t.player(10), t.table, Table.feast("meat_feast", new Feast(8, left, Set.of(guests))));
        return t.dishes().getFirst();
    }

    private Feast now() {
        return Table.of(t.displays.item(t.dishes().getFirst()).orElseThrow()).orElseThrow();
    }

    @Test
    void onePortionEach() {
        Interaction dish = feast(8);
        Player guest = t.player(20);
        assertTrue(t.service.eat(guest, dish), "también sin hambre");
        assertEquals(new Feast(8, 7, Set.of(guest.getUniqueId())), now());
        t.tick += 20;
        assertFalse(t.service.eat(guest, dish));
        verify(t.lang).send(guest, "served.already", "left", 7);
        assertTrue(t.service.eat(t.player(5), dish));
        assertEquals(6, now().left());
        assertEquals(2, t.eaten.size());
    }

    @Test
    void lastPortionLeavesTheTray() {
        Interaction dish = feast(1);
        assertTrue(t.service.eat(t.player(5), dish));
        assertEquals("tray_large", t.served());
        t.service.eat(t.player(5, new ItemStack[1]), dish);
        assertEquals(1, t.eaten.size(), "el segundo recoge la bandeja, no come");
    }

    /** Recogerlo y volver a servirlo no da otra porción. */
    @Test
    void movingItKeepsTheGuests() {
        Interaction dish = feast(8);
        Player guest = t.player(5, new ItemStack[2]);
        t.service.eat(guest, dish);
        assertTrue(t.service.take(guest, dish));
        ArgumentCaptor<ItemStack> taken = ArgumentCaptor.forClass(ItemStack.class);
        verify(guest.getInventory()).addItem(taken.capture());
        t.tick += 20;
        assertEquals(Result.OK, t.service.serve(guest, t.table, taken.getValue()));
        t.tick += 20;
        assertFalse(t.service.eat(guest, t.dishes().getFirst()));
        assertEquals(7, now().left());
    }

    @Test
    void cancelledOrCreativeSpendsNothing() {
        Interaction dish = feast(8);
        t.cancelMeal = true;
        assertFalse(t.service.eat(t.player(5), dish));
        t.cancelMeal = false;
        Player creative = t.player(5);
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);
        assertTrue(t.service.eat(creative, dish));
        assertEquals(new Feast(8, 8, Set.of()), now());
    }

    @Test
    void threeTogether() {
        Interaction dish = feast(8);
        Player near = t.player(5);
        Player far = t.player(5);
        Player third = t.player(5);
        Location at = dish.getLocation();
        when(near.getLocation()).thenReturn(at.clone().add(7, 0, 0));
        when(third.getLocation()).thenReturn(at.clone().add(0, 0, 8));
        when(far.getLocation()).thenReturn(at.clone().add(9, 0, 0));
        when(t.world.world.getPlayers()).thenReturn(List.of(near, far, third));
        t.service.eat(near, dish);
        assertEquals(0, t.shared, "dos cerca no bastan");
        when(far.getLocation()).thenReturn(at.clone().add(3, 0, 0));
        t.service.eat(far, dish);
        assertEquals(1, t.shared);
    }
}
