package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que hay alrededor de una máquina de zona. */
class FakeZone extends FakeWorld implements ZoneWorld {
    final List<Loose> items = new ArrayList<>();
    final List<Orb> orbs = new ArrayList<>();
    final UUID swallowed = UUID.randomUUID();
    int looks;

    /** Un ítem suelto que cualquiera puede coger. */
    Loose drop(ItemStack s, int x) {
        Loose l = new Loose(UUID.randomUUID(), new BlockPos("w", x, 64, 0), s, 0, 500, null, null, true, false);
        items.add(l);
        return l;
    }

    Orb orb(long points, int x) {
        Orb o = new Orb(UUID.randomUUID(), new BlockPos("w", x, 64, 0), points, false);
        orbs.add(o);
        return o;
    }

    @Override public List<Loose> items(BlockPos center, int radius) {
        looks++;
        return List.copyOf(items);
    }

    @Override public List<Orb> orbs(BlockPos center, int radius) {
        looks++;
        return List.copyOf(orbs);
    }

    @Override public List<UUID> take(UUID entity) {
        if (!items.removeIf(l -> l.id().equals(entity)) && !orbs.removeIf(o -> o.id().equals(entity))) throw new AssertionError("no está");
        return List.of(swallowed, entity);
    }

    final List<Animal> animals = new ArrayList<>();
    final java.util.Map<Counted, Integer> counts = new java.util.EnumMap<>(Counted.class);
    int power;
    int writes;
    boolean cancelled;

    /** Uno sano y sin dueño; {@code age} negativa es una cría. */
    Animal animal(String species, int age, int x) {
        Animal a = new Animal(UUID.randomUUID(), new BlockPos("w", x, 64, 0), species, age, age == 0, false);
        animals.add(a);
        return a;
    }

    private void replace(UUID id, java.util.function.UnaryOperator<Animal> by) {
        animals.replaceAll(a -> a.id().equals(id) ? by.apply(a) : a);
    }

    Animal find(UUID id) {
        return animals.stream().filter(a -> a.id().equals(id)).findFirst().orElseThrow();
    }

    @Override public List<Animal> animals(BlockPos center, int radius) { return List.copyOf(animals); }

    @Override public boolean food(String material) { return List.of("WHEAT", "CARROT", "TROPICAL_FISH_BUCKET").contains(material); }

    @Override public boolean eats(UUID animal, ItemStack food) {
        return find(animal).species().equals(food.getType().name().equals("WHEAT") ? "COW" : "PIG");
    }

    @Override public boolean love(UUID animal, UUID owner) {
        if (!cancelled) replace(animal, a -> new Animal(a.id(), a.at(), a.species(), 0, false, a.foreign()));
        return !cancelled;
    }

    @Override public void grow(UUID animal) {
        replace(animal, a -> new Animal(a.id(), a.at(), a.species(), a.age() - a.age() / 10, a.ready(), a.foreign()));
    }

    @Override public int count(Counted what, BlockPos center, int radius, UUID owner) { return counts.getOrDefault(what, 0); }

    @Override public int power(BlockPos p) { return power; }

    @Override public void power(BlockPos p, int level) {
        writes++;
        power = level;
    }
}
