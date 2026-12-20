package com.sack.rpgroll.traders.reputation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

class FactionPricesTest {

    static final UUID ANA = new UUID(0, 1);
    static final String GUILD = "gremio_subterraneo";

    /** Un Ascension donde solo existe el Reino. */
    static final FactionLink ASCENSION = new FactionLink() {
        @Override
        public boolean exists(String faction) {
            return faction.equals("kingdom");
        }

        @Override
        public void add(UUID player, String faction, int points) {
        }
    };

    final Shop shop = new Shop();
    final ReputationService service = shop.reputation;
    final TraderDef goblin = shop.registry.trader("cave_goblin").orElseThrow();

    FactionPricesTest() {
        service.set(ANA, Target.faction(GUILD), 50);
    }

    void guildIn(String ascension) {
        shop.put(new FactionDef(GUILD, "Gremio", ascension));
    }

    @Test
    void ownFactionGivesItsDiscount() {
        guildIn(null);
        service.link(ASCENSION);
        assertEquals(0.02, service.factionDiscount(ANA, GUILD));
        assertEquals(0, service.factionDiscount(new UUID(0, 2), GUILD));
        assertEquals(GUILD, service.priceFaction(goblin));
    }

    /** Si no, un jugador del Reino cobraría los dos descuentos. */
    @Test
    void linkedFactionLeavesTheDiscountToAscension() {
        guildIn("kingdom");
        service.link(ASCENSION);
        assertEquals(0, service.factionDiscount(ANA, GUILD));
        assertEquals("kingdom", service.priceFaction(goblin));
    }

    @Test
    void sameIdOnBothSidesCountsOnce() {
        shop.put(new FactionDef("kingdom", "Reino", "kingdom"));
        service.set(ANA, Target.faction("kingdom"), 50);
        assertEquals(0.02, service.factionDiscount(ANA, "kingdom"));
        service.link(ASCENSION);
        assertEquals(0, service.factionDiscount(ANA, "kingdom"));
    }

    @Test
    void withoutAscensionOrWithAWrongIdItIsOwn() {
        guildIn("kingdom");
        assertEquals(0.02, service.factionDiscount(ANA, GUILD));
        assertEquals(GUILD, service.priceFaction(goblin));
        guildIn("reino");
        service.link(ASCENSION);
        assertEquals(0.02, service.factionDiscount(ANA, GUILD));
        assertEquals(GUILD, service.priceFaction(goblin));
    }

    @Test
    void factionsOfOthersAreNotOurs() {
        assertEquals(0, service.factionDiscount(ANA, "kingdom"));
        assertNull(service.priceFaction(shop.registry.trader("blacksmith").orElseThrow()));
    }

    @Test
    void wrongLinksAreToldOnlyWithAscension() {
        guildIn("reino");
        shop.put(new FactionDef("kingdom", "Reino", null));
        assertEquals(List.of(), service.linkProblems());
        service.link(ASCENSION);
        List<String> problems = service.linkProblems();
        assertEquals(2, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("reino")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("ascension-faction: kingdom")), problems.toString());
        guildIn("kingdom");
        assertEquals(1, service.linkProblems().size());
    }

    /** Un Ascension de otra versión no puede dejar a Traders sin arrancar. */
    @Test
    void anAscensionThatDoesNotFitIsNotLinked() {
        List<String> warnings = new java.util.ArrayList<>();
        assertEquals(FactionLink.NONE, FactionLink.orNone(() -> {
            throw new NoSuchMethodError("factions()");
        }, warnings::add));
        assertEquals(1, warnings.size());
        assertEquals(ASCENSION, FactionLink.orNone(() -> ASCENSION, warnings::add));
        assertEquals(1, warnings.size());
    }
}
