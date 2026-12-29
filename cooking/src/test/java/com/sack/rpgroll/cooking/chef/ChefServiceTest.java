package com.sack.rpgroll.cooking.chef;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChefServiceTest {

    private static final UUID ANA = new UUID(0, 1);

    private final Map<UUID, Chef> disk = new HashMap<>();
    /** Con {@code slow}, lo que la base aún no ha contestado. */
    private final List<Runnable> pending = new ArrayList<>();
    private final List<String> told = new ArrayList<>();
    private boolean slow;
    private boolean down;
    private int saves;

    private final ChefStore store = new ChefStore() {
        @Override
        public CompletableFuture<Chef> load(UUID player) {
            return answer(() -> disk.getOrDefault(player, new Chef()).copy());
        }

        @Override
        public CompletableFuture<Void> save(UUID player, Chef chef) {
            return answer(() -> {
                saves++;
                disk.put(player, chef);
                return null;
            });
        }
    };

    private final ChefService service = new ChefService(store, () -> new Unlocks(com.sack.rpgroll.cooking.plan.Bundled.get(), ChefRulesTest.RULES), Runnable::run, new ChefService.Listener() {
        @Override
        public void leveled(UUID player, int level) {
            told.add("nivel " + level);
        }

        @Override
        public void mastered(UUID player, String dish, int rank) {
            told.add(dish + " " + rank);
        }

        @Override
        public void challenged(UUID player, com.sack.rpgroll.cooking.model.Challenge challenge) {
            told.add(challenge.id());
        }
    });

    private <T> CompletableFuture<T> answer(java.util.function.Supplier<T> work) {
        CompletableFuture<T> out = new CompletableFuture<>();
        Runnable run = () -> {
            if (down) {
                out.completeExceptionally(new IllegalStateException("sin base"));
            } else {
                out.complete(work.get());
            }
        };
        if (slow) {
            pending.add(run);
        } else {
            run.run();
        }
        return out;
    }

    private void answerAll() {
        while (!pending.isEmpty()) {
            pending.removeFirst().run();
        }
    }

    private void cook(int times) {
        for (int i = 0; i < times; i++) {
            service.cooked(ANA, "loaf", true, 4, 1, 1);
        }
    }

    @Test
    void cookingIsSavedAndTellsLevelAndMasteryOnce() {
        service.join(ANA);
        cook(5);
        assertEquals(List.of("nivel 2", "loaf 1"), told);
        assertEquals(0, saves);
        service.tick();
        service.tick();
        assertEquals(1, saves);
        assertEquals(new Chef.Dish(5, 1), disk.get(ANA).dish("loaf"));
    }

    @Test
    void whatFinishesWhileAwayIsThereOnReturn() {
        service.cooked(ANA, "loaf", true, 4, 1, 1);
        assertEquals(1, disk.get(ANA).dish("loaf").cooked());
        assertTrue(service.chef(ANA).isEmpty());
        service.join(ANA);
        assertEquals(1, service.chef(ANA).orElseThrow().dish("loaf").cooked());
    }

    @Test
    void leavingBeforeItLoadsDoesNotEraseAnything() {
        disk.put(ANA, new Chef());
        disk.get(ANA).xp = 900;
        slow = true;
        service.join(ANA);
        service.quit(ANA);
        service.join(ANA);
        service.quit(ANA);
        answerAll();
        assertEquals(900, disk.get(ANA).xp);
        assertEquals(0, saves);
    }

    @Test
    void whatHappensBeforeItLoadsIsAdded() {
        disk.put(ANA, new Chef());
        disk.get(ANA).xp = 900;
        slow = true;
        service.join(ANA);
        cook(1);
        assertTrue(service.chef(ANA).isEmpty());
        answerAll();
        assertEquals(913, service.chef(ANA).orElseThrow().xp);
        service.quit(ANA);
        answerAll();
        assertEquals(913, disk.get(ANA).xp);
    }

    @Test
    void comingBackWhileItSavesKeepsTheSameChef() {
        service.join(ANA);
        cook(1);
        slow = true;
        service.quit(ANA);
        service.join(ANA);
        cook(1);
        answerAll();
        assertEquals(2, service.chef(ANA).orElseThrow().dish("loaf").cooked());
        service.quit(ANA);
        answerAll();
        assertEquals(2, disk.get(ANA).dish("loaf").cooked());
        assertTrue(service.chef(ANA).isEmpty());
    }

    @Test
    void withoutADatabaseNothingIsLost() {
        down = true;
        service.join(ANA);
        cook(3);
        service.tick();
        assertTrue(service.chef(ANA).isEmpty());
        down = false;
        service.tick();
        assertEquals(3, service.chef(ANA).orElseThrow().dish("loaf").cooked());
        down = true;
        service.tick();
        service.quit(ANA);
        down = false;
        service.tick();
        assertEquals(3, disk.get(ANA).dish("loaf").cooked());
    }

    @Test
    void closingWritesWhatIsLeft() {
        service.join(ANA);
        cook(2);
        service.close();
        assertEquals(2, disk.get(ANA).dish("loaf").cooked());
    }

    @Test
    void aChallengeIsToldOnce() {
        service.join(ANA);
        cook(26);
        assertEquals(1, told.stream().filter("daily_bread"::equals).count());
        for (String dish : List.of("toast", "cookies", "coffee", "tea", "quesadilla")) {
            service.cooked(ANA, dish, true, 3, 0, 1);
        }
        assertEquals(1, told.stream().filter("first_menu"::equals).count());
    }

    @Test
    void whatIsLearnedAndChosenIsKept() {
        assertEquals(false, service.learn(ANA, "ramen"), "sin perfil no se aprende nada");
        service.join(ANA);
        assertTrue(service.learn(ANA, "ramen"));
        assertEquals(false, service.learn(ANA, "ramen"));
        service.specialize(ANA, com.sack.rpgroll.cooking.model.Specialty.STEWS);
        service.quit(ANA);
        assertEquals(java.util.Set.of("ramen"), disk.get(ANA).learned);
        assertEquals(com.sack.rpgroll.cooking.model.Specialty.STEWS, disk.get(ANA).specialty);
    }

    /** Lo de sus máquinas enseña menos, y ni sube la maestría ni cuenta para los desafíos. */
    @Test
    void aMachineTeachesLessAndMastersNothing() {
        service.join(ANA);
        for (int i = 0; i < 300; i++) {
            service.automated(ANA, "tomato_soup", true, 1, 0.25);
        }
        Chef ana = service.chef(ANA).orElseThrow();
        assertTrue(ana.xp >= 300);
        assertEquals(0, ana.dish("tomato_soup").cooked());
        assertTrue(told.stream().allMatch(s -> s.startsWith("nivel ")), told.toString());
        long before = ana.xp;
        service.cooked(ANA, "burger", true, 6, 0, 1);
        long byHand = ana.xp - before;
        before = ana.xp;
        service.automated(ANA, "pizza", true, 6, 0.25);
        assertTrue(byHand > 3 * (ana.xp - before));
    }
}
