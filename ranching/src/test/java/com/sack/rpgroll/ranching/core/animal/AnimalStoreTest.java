package com.sack.rpgroll.ranching.core.animal;

import com.sack.rpgroll.ranching.core.genetics.AllelePair;
import com.sack.rpgroll.ranching.core.genetics.AncestorRef;
import com.sack.rpgroll.ranching.core.genetics.BreedingOutcome;
import com.sack.rpgroll.ranching.core.genetics.GeneMutation;
import com.sack.rpgroll.ranching.core.genetics.MutationEffectType;
import com.sack.rpgroll.ranching.core.species.GrowthStage;
import com.sack.rpgroll.ranching.core.species.Sex;

import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnimalStoreTest {

    @TempDir
    File dataFolder;

    private AnimalStore store(List<Runnable> pending) {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("test"));
        Server server = mock(Server.class);
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(scheduler);
        when(scheduler.runTaskAsynchronously(eq(plugin), any(Runnable.class))).thenAnswer(invocation -> {
            pending.add(invocation.getArgument(1));
            return null;
        });
        return new AnimalStore(plugin);
    }

    private AnimalStore store() {
        return store(new ArrayList<>());
    }

    private static Animal cow(UUID id) {
        Animal animal = new Animal(id, "cow", "holstein", Sex.FEMALE,
                Map.of("milk_production", new AllelePair(0.7, 0.4)), Map.of("milk_production", 0.7), List.of(),
                null, null, List.of(), 0, 600, 1000L);
        animal.setStage(GrowthStage.ADULT);
        return animal;
    }

    @Test
    void aPregnancySurvivesARestartWithItsWholeLitter() {
        UUID motherId = UUID.randomUUID();
        UUID fatherId = UUID.randomUUID();
        Animal mother = cow(motherId);

        BreedingOutcome outcome = new BreedingOutcome(Map.of("milk_production", new AllelePair(0.9, 0.2)),
                Map.of("milk_production", 1.8),
                List.of(new GeneMutation("golden_coat", "Pelaje dorado", MutationEffectType.COSMETIC_TAG, 0, 0.01)));
        PendingOffspring calf = new PendingOffspring(outcome, Sex.MALE, "jersey", 1,
                List.of(new AncestorRef(fatherId, "Toro", "cow")), motherId, fatherId);
        mother.startPregnancy(7000, List.of(calf));

        store().save(mother);
        List<Animal> loaded = store().loadAll();

        assertEquals(1, loaded.size());
        Animal back = loaded.get(0);
        assertTrue(back.isPregnant());
        assertEquals(7000, back.pregnancyRemainingTicks());

        PendingOffspring restored = back.pendingLitter().get(0);
        assertEquals(Sex.MALE, restored.sex());
        assertEquals("jersey", restored.breedId());
        assertEquals(1, restored.generation());
        assertEquals(motherId, restored.motherId());
        assertEquals(fatherId, restored.fatherId());
        assertEquals(new AllelePair(0.9, 0.2), restored.outcome().genotype().get("milk_production"));
        assertEquals(1.8, restored.outcome().phenotype().get("milk_production"));
        assertEquals("golden_coat", restored.outcome().triggeredMutations().get(0).id());
        assertEquals(MutationEffectType.COSMETIC_TAG, restored.outcome().triggeredMutations().get(0).effectType());
        assertEquals(fatherId, restored.ancestry().get(0).id());
    }

    @Test
    void aNameSurvivesARestartWithoutColorCodesAndWithinTheLimit() {
        Animal named = cow(UUID.randomUUID());
        named.setName("  &4Lola §lla vaca más larga del rancho entero  ");

        store().save(named);
        String back = store().loadAll().get(0).name();

        assertEquals("Lola la vaca más larga d", back);
        assertEquals(Animal.MAX_NAME_LENGTH, back.length());

        named.setName(" ");
        assertEquals(null, named.name());
    }

    @Test
    void anAnimalThatIsNotPregnantStaysThatWay() {
        store().save(cow(UUID.randomUUID()));

        Animal back = store().loadAll().get(0);

        assertFalse(back.isPregnant());
        assertTrue(back.pendingLitter().isEmpty());
    }

    @Test
    void anOlderAutosaveCannotUndoASynchronousSale() {
        var pending = new ArrayList<Runnable>();
        AnimalStore store = store(pending);
        Animal animal = cow(UUID.randomUUID());
        animal.setOwnerId(UUID.randomUUID());
        animal.setSalePrice(50);
        store.saveAllAsync(List.of(animal));

        UUID buyer = UUID.randomUUID();
        animal.setOwnerId(buyer);
        animal.setSalePrice(0);
        store.save(animal);
        pending.getFirst().run();

        Animal saved = store.loadAll().getFirst();
        assertEquals(buyer, saved.ownerId());
        assertFalse(saved.isForSale());
    }

    @Test
    void anOlderAutosaveCannotOverwriteANewerAutosave() {
        var pending = new ArrayList<Runnable>();
        AnimalStore store = store(pending);
        Animal animal = cow(UUID.randomUUID());
        animal.setName("Antes");
        store.saveAllAsync(List.of(animal));
        animal.setName("Después");
        store.saveAllAsync(List.of(animal));

        pending.get(1).run();
        pending.get(0).run();

        assertEquals("Después", store.loadAll().getFirst().name());
    }

    @Test
    void neitherAutosaveNorDirectSaveRestoresADeletedAnimal() {
        var pending = new ArrayList<Runnable>();
        AnimalStore store = store(pending);
        Animal animal = cow(UUID.randomUUID());
        store.save(animal);
        store.saveAllAsync(List.of(animal));

        store.delete(animal.id());
        pending.getFirst().run();
        store.save(animal);

        assertTrue(store.loadAll().isEmpty());
    }

}
