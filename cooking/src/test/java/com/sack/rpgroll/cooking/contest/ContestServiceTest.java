package com.sack.rpgroll.cooking.contest;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

class ContestServiceTest {

    private static final long HOUR = 3_600_000;
    private final World world = new World();
    private final Board board = new Board();
    private final Set<UUID> online = new HashSet<>();
    private final List<String> news = new ArrayList<>();
    private final Map<Integer, List<String>> rewards = new HashMap<>(Map.of(1, List.of("eco give {player} 5")));
    private final Map<ItemStack, Quality> quality = new IdentityHashMap<>();
    private MockedStatic<Qualities> qualities;
    private long now = 1_000_000;
    private ContestService service;

    @BeforeEach
    void setUp() {
        world.content = Bundled.get();
        qualities = mockStatic(Qualities.class, CALLS_REAL_METHODS);
        qualities.when(() -> Qualities.of(any())).thenAnswer(i -> quality.getOrDefault(i.<ItemStack>getArgument(0), Quality.COMMON));
        service = start();
    }

    @AfterEach
    void tearDown() {
        qualities.close();
    }

    private ContestService start() {
        return new ContestService(board, () -> world.service.kitchen(), () -> rewards, () -> now, Runnable::run, new ContestService.Events() {
            @Override
            public void started(Contest contest) {
                news.add("empieza " + contest.dish());
            }

            @Override
            public void finished(Contest contest) {
                news.add("acaba " + contest.ranking().size());
            }

            @Override
            public boolean online(UUID player) {
                return online.contains(player);
            }

            @Override
            public void reward(ContestStore.Prize prize, List<String> commands) {
                news.add("premio " + prize.place() + " " + prize.player().getLeastSignificantBits());
            }
        });
    }

    private ItemStack taco(int amount, Quality q) {
        ItemStack item = Live.stack(ItemRef.own("beef_taco"), amount);
        quality.put(item, q);
        return item;
    }

    private Player with(ItemStack... items) {
        return world.player(Live.inventory(java.util.Arrays.copyOf(items, 36)));
    }

    @Test
    void theBestQualityWinsAndTiesGoToTheFirst() {
        assertTrue(service.start("beef_taco", HOUR));
        assertFalse(service.start("beef_taco", HOUR));
        Player ana = with(taco(1, Quality.at(1)), taco(2, Quality.at(3)));
        Player leo = with(taco(1, Quality.at(3)));
        Player eva = with();
        assertEquals(Quality.at(3), service.carried(ana).orElseThrow());
        assertEquals(ContestService.Result.OK, service.enter(ana));
        now++;
        assertEquals(ContestService.Result.OK, service.enter(leo));
        assertEquals(ContestService.Result.NO_DISH, service.enter(eva));
        assertEquals(2, Live.count(ana.getInventory().getStorageContents()).get(ItemRef.own("beef_taco")));
        assertEquals(List.of(ana.getUniqueId(), leo.getUniqueId()), service.open().orElseThrow().ranking().stream().map(Contest.Entry::player).toList());
    }

    @Test
    void takesNothingIfItDoesNotImprove() {
        service.start("beef_taco", HOUR);
        Player ana = with(taco(1, Quality.at(2)));
        service.enter(ana);
        ana.getInventory().setItem(0, taco(1, Quality.at(2)));
        assertEquals(ContestService.Result.NOT_BETTER, service.enter(ana));
        assertEquals(1, Live.count(ana.getInventory().getStorageContents()).get(ItemRef.own("beef_taco")));
        ana.getInventory().setItem(0, taco(1, Quality.at(4)));
        assertEquals(ContestService.Result.OK, service.enter(ana));
        assertEquals(1, service.open().orElseThrow().ranking().size());
        assertEquals(4, service.open().orElseThrow().ranking().getFirst().quality());
    }

    @Test
    void endsOnTimeAndGivesEachPrizeOnce() {
        service.start("beef_taco", HOUR);
        Player ana = with(taco(1, Quality.at(2)));
        Player leo = with(taco(1, Quality.at(1)));
        service.enter(ana);
        service.enter(leo);
        now += HOUR;
        assertEquals(ContestService.Result.NONE, service.enter(leo));
        service.tick();
        assertTrue(service.open().isEmpty());
        assertTrue(service.last().orElseThrow().closed());
        service.tick();
        assertEquals(List.of("empieza beef_taco", "acaba 2"), news); // la ganadora no está
        online.add(ana.getUniqueId());
        online.add(leo.getUniqueId());
        service.tick();
        service.tick();
        assertEquals(List.of("empieza beef_taco", "acaba 2", "premio 1 " + ana.getUniqueId().getLeastSignificantBits()), news);
        assertTrue(service.start("beef_taco", HOUR));
    }

    @Test
    void givesOldPrizesAfterRestarting() {
        UUID ana = new UUID(0, 50);
        board.prizes = List.of(new ContestStore.Prize(new UUID(1, 1), ana, "beef_taco", 3, 1));
        online.add(ana);
        service = start();
        service.tick();
        service.tick();
        assertEquals(List.of("premio 1 50"), news);
    }

    @Test
    void aBrokenDatabaseGivesNothingTwice() {
        service.start("beef_taco", HOUR);
        Player ana = with(taco(1, Quality.at(2)));
        online.add(ana.getUniqueId());
        service.enter(ana);
        now += HOUR;
        board.broken = true;
        service.tick();
        assertTrue(service.open().isPresent());
        board.broken = false;
        service.tick();
        assertTrue(service.open().isPresent()); // aún descansa
        now += ContestService.RETRY;
        service.tick();
        service.tick();
        assertEquals(3, news.size());
        board.broken = true;
        assertFalse(start().available());
    }

    @Test
    void onlyDishesWithQuality() {
        assertFalse(service.start("no_existe", HOUR));
        assertFalse(service.start("knife_iron", HOUR));
        assertFalse(service.start("beef_taco", 0));
        assertEquals(ContestService.Result.NONE, service.enter(with()));
    }

    @Test
    void readsTheRewards() {
        YamlConfiguration config = new YamlConfiguration();
        assertEquals(Map.of(), ContestNews.rewards(config));
        config.set("contests.rewards.1", List.of("a", "b"));
        config.set("contests.rewards.cero", List.of("c"));
        assertEquals(Map.of(1, List.of("a", "b")), ContestNews.rewards(config));
    }

    /** Lo que se entregara entonces no tendría puesto. */
    @Test
    void nobodyEntersWhileItCloses() {
        service.start("beef_taco", HOUR);
        Player ana = with(taco(1, Quality.at(2)));
        board.slow = new java.util.concurrent.CompletableFuture<>();
        assertTrue(service.finish());
        assertEquals(ContestService.Result.NONE, service.enter(ana));
        assertEquals(1, Live.count(ana.getInventory().getStorageContents()).get(ItemRef.own("beef_taco")));
        board.slow.complete(true);
        assertTrue(service.last().orElseThrow().ranking().isEmpty());
    }
}
