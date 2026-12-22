package com.sack.rpgroll.traders.reputation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class ReputationServiceTest {

    static final UUID ANA = new UUID(0, 1);
    static final Target GOBLIN = Target.trader("cave_goblin");
    static final Target GUILD = Target.faction("gremio_subterraneo");

    final Shop shop = new Shop();
    final ReputationService service = shop.reputation;
    final TraderDef goblin = shop.registry.trader("cave_goblin").orElseThrow();
    final TradeDef iron = Fixtures.trade("cave_goblin_iron");

    static TradeDef giving(Map<String, Double> reputation) {
        TradeDef t = Fixtures.trade("cave_goblin_iron");
        return new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), t.kind(), t.price(),
                t.stock(), t.special(), Requirement.NONE, reputation);
    }

    @Test
    void everyoneStartsUnknown() {
        assertEquals(0, service.points(ANA, GOBLIN));
        assertEquals("unknown", service.level(ANA, GOBLIN).id());
        assertFalse(service.closed(ANA, goblin));
        assertEquals(List.of(), service.standings(ANA));
        assertTrue(shop.store.reputation.isEmpty());
    }

    @Test
    void tradingGivesPointsAndHalfToTheFaction() {
        service.traded(ANA, goblin, iron, 100, 1);
        assertEquals(3, service.points(ANA, GOBLIN));
        assertEquals(1.5, service.points(ANA, GUILD));
        assertEquals(0, service.points(new UUID(0, 2), GOBLIN));
    }

    @Test
    void theDailyCapHoldsAndComesBackTomorrow() {
        service.traded(ANA, goblin, iron, 100, 30);
        assertEquals(40, service.points(ANA, GOBLIN));
        assertEquals(20, service.points(ANA, GUILD));
        for (int i = 0; i < 500; i++) {
            service.traded(ANA, goblin, iron, 100, 1);
        }
        assertEquals(40, service.points(ANA, GOBLIN));
        shop.clock.advance(Duration.ofDays(1));
        service.traded(ANA, goblin, iron, 100, 1);
        assertEquals(43, service.points(ANA, GOBLIN));
    }

    @Test
    void turningTheClockBackDoesNotGiveMore() {
        service.traded(ANA, goblin, iron, 100, 30);
        service.greeted(ANA, goblin);
        shop.clock.advance(Duration.ofDays(-1));
        service.traded(ANA, goblin, iron, 100, 30);
        service.greeted(ANA, goblin);
        assertEquals(42, service.points(ANA, GOBLIN));
    }

    @Test
    void theGreetingCountsOnceADay() {
        service.greeted(ANA, goblin);
        service.greeted(ANA, goblin);
        assertEquals(2, service.points(ANA, GOBLIN));
        shop.clock.advance(Duration.ofDays(1));
        service.greeted(ANA, goblin);
        assertEquals(4, service.points(ANA, GOBLIN));
    }

    @Test
    void crossingALevelIsToldOnceInBothDirections() {
        service.set(ANA, GOBLIN, 49);
        assertEquals(List.of(), shop.levelChanges);
        service.traded(ANA, goblin, iron, 0, 1);
        service.traded(ANA, goblin, iron, 0, 1);
        assertEquals(1, shop.levelChanges.size(), shop.levelChanges.toString());
        assertEquals("unknown", shop.levelChanges.getFirst().from().id());
        assertEquals("neutral", shop.levelChanges.getFirst().to().id());
        assertEquals(GOBLIN, shop.levelChanges.getFirst().target());
        service.set(ANA, GOBLIN, 0);
        assertEquals("unknown", shop.levelChanges.getLast().to().id());
    }

    @Test
    void aTradeCanUpsetOthersWithoutLimitAndPleaseThemWithinTheirs() {
        shop.put(new FactionDef("otra", "Otra", null));
        service.traded(ANA, goblin, giving(Map.of("otra", -3.0)), 0, 50);
        assertEquals(-150, service.points(ANA, Target.faction("otra")));
        service.traded(ANA, goblin, giving(Map.of("blacksmith", 30.0, "no_existe", 5.0)), 0, 5);
        assertEquals(40, service.points(ANA, Target.trader("blacksmith")));
        assertEquals(4, service.standings(ANA).size()); // goblin, su gremio, otra y la herrera
    }

    @Test
    void theRangeIsRespected() {
        service.set(ANA, GOBLIN, 99_999);
        assertEquals(10_000, service.points(ANA, GOBLIN));
        service.traded(ANA, goblin, iron, 100, 1);
        assertEquals(10_000, service.points(ANA, GOBLIN));
        assertEquals(0, service.points(ANA, GUILD)); // lo que no entró tampoco llega a la facción
        service.set(ANA, GOBLIN, -99_999);
        assertEquals(-500, service.points(ANA, GOBLIN));
    }

    @Test
    void hostileFadesUntilTheShopOpensAgain() {
        service.set(ANA, GOBLIN, -150);
        assertTrue(service.closed(ANA, goblin));
        shop.clock.advance(Duration.ofDays(4));
        assertEquals(-110, service.points(ANA, GOBLIN));
        assertTrue(service.closed(ANA, goblin));
        shop.clock.advance(Duration.ofDays(1));
        assertEquals(-100, service.points(ANA, GOBLIN));
        assertFalse(service.closed(ANA, goblin));
        shop.clock.advance(Duration.ofDays(45));
        assertEquals(-100, service.points(ANA, GOBLIN));
    }

    @Test
    void recoveryStartsFromWhatWasLeftAndCanBeTurnedOff() {
        service.set(ANA, GUILD, -150);
        shop.clock.advance(Duration.ofDays(2));
        service.traded(ANA, shop.registry.trader("blacksmith").orElseThrow(),
                giving(Map.of("gremio_subterraneo", -10.0)), 0, 1);
        assertEquals(-140, service.points(ANA, GUILD));
        assertTrue(service.closed(ANA, goblin)); // la facción también cierra
        shop.reputationSettings = Settings.reputation("recovery-per-day: 0");
        shop.clock.advance(Duration.ofDays(100));
        assertEquals(-140, service.points(ANA, GUILD));
    }

    @Test
    void questsMatchByPattern() {
        shop.reputationSettings = Settings.reputation("sources: {quests: ["
                + "{quest: 'mineria_*', target: gremio_subterraneo, points: 25},"
                + "{quest: 'mineria_3', target: cave_goblin, points: 10}, {quest: '*', target: fantasma, points: 9}]}");
        service.quest(ANA, "cocina_1");
        assertEquals(0, service.points(ANA, GUILD));
        service.quest(ANA, "Mineria_3");
        assertEquals(10, service.points(ANA, GOBLIN));
        assertEquals(30, service.points(ANA, GUILD));
    }

    @Test
    void whatIsEarnedGoesToAscensionInWholePoints() {
        List<String> sent = new ArrayList<>();
        service.link(new FactionLink() {
            @Override
            public boolean exists(String faction) {
                return faction.equals("kingdom");
            }

            @Override
            public void add(UUID player, String faction, int points) {
                sent.add(faction + " " + points);
            }
        });
        shop.put(new FactionDef("gremio_subterraneo", "Gremio", "kingdom")).put(new FactionDef("otra", "O", "nada"));
        shop.reputationSettings = Settings.reputation("sources: {quests: ["
                + "{quest: poco, target: gremio_subterraneo, points: 0.4}, {quest: mal, target: gremio_subterraneo,"
                + " points: -3}, {quest: poco, target: otra, points: 7}]}");
        service.quest(ANA, "poco");
        service.quest(ANA, "poco");
        assertEquals(List.of(), sent);
        service.quest(ANA, "poco");
        assertEquals(List.of("kingdom 1"), sent);
        service.quest(ANA, "mal");
        assertEquals(List.of("kingdom 1", "kingdom -3"), sent);
        service.set(ANA, GUILD, 500);
        assertEquals(2, sent.size());
    }

    /** Lo de los contratos: ni tiene tope diario ni gasta el de comerciar. */
    @Test
    void grantedPointsSpreadButDoNotUseTheDailyCap() {
        service.grant(ANA, GOBLIN, 100);
        assertEquals(100, service.points(ANA, GOBLIN));
        assertEquals(50, service.points(ANA, GUILD));
        assertEquals(0, shop.store.reputation.get(ANA + "|trader:cave_goblin").dayGain());
    }

    /** Haber entrado a la tienda es conocerlo; que suene su nombre en un encargo, no. */
    @Test
    void theKnownOnesAreTheVisitedOnes() {
        shop.reputationSettings = Settings.reputation("sources: { daily-greeting: 0 }");
        service.greeted(ANA, goblin);
        service.greeted(ANA, goblin);
        service.grant(ANA, Target.trader("farmer"), 10);
        assertEquals(List.of(goblin), service.known(ANA));
        assertEquals(0, service.points(ANA, GOBLIN));
        ReputationService again = shop.newReputation();
        again.load();
        assertEquals(List.of(goblin), again.known(ANA));
        shop.store.reputation.put("x", new com.sack.rpgroll.traders.storage.ReputationRow(ANA, "trader:retirado", 0, 0, 0, 0, 5));
        again.load();
        assertEquals(List.of(goblin), again.known(ANA));
    }

    @Test
    void settingDoesNotSpreadToTheFaction() {
        service.set(ANA, GOBLIN, 300);
        assertEquals(0, service.points(ANA, GUILD));
        assertEquals("known", shop.levelChanges.getFirst().to().id());
    }

    @Test
    void everythingSurvivesARestart() {
        service.traded(ANA, goblin, iron, 100, 30);
        service.greeted(ANA, goblin);
        ReputationService again = shop.newReputation();
        again.load();
        assertEquals(42, again.points(ANA, GOBLIN));
        assertEquals(21, again.points(ANA, GUILD));
        again.traded(ANA, goblin, iron, 100, 30); // el tope de hoy ya estaba gastado
        again.greeted(ANA, goblin);
        assertEquals(42, again.points(ANA, GOBLIN));
    }

    /** Lo que se quita del contenido no sale en la lista; sus puntos siguen guardados. */
    @Test
    void standingsSkipWhatNoLongerExists() {
        service.set(ANA, Target.trader("retirado"), 5);
        service.set(ANA, GOBLIN, 60);
        assertEquals(List.of(new ReputationService.Standing(GOBLIN, 60, service.level(ANA, GOBLIN))),
                service.standings(ANA));
    }

    @Test
    void targetsById() {
        assertEquals(GOBLIN, service.target("cave_goblin").orElseThrow());
        assertEquals(GUILD, service.target("gremio_subterraneo").orElseThrow());
        assertTrue(service.target("nadie").isEmpty());
    }

    @Test
    void theLevelWithTheTraderGivesItsDiscount() {
        assertEquals(0, service.discount(ANA, goblin));
        service.set(ANA, GUILD, 600);
        assertEquals(0, service.discount(ANA, goblin)); // el de la facción va aparte
        service.set(ANA, GOBLIN, 200);
        assertEquals(0.04, service.discount(ANA, goblin));
    }
}
