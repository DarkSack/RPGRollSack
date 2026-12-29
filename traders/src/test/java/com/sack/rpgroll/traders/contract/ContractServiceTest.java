package com.sack.rpgroll.traders.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.contract.ContractService.BoardOffer;
import com.sack.rpgroll.traders.contract.ContractService.Need;
import com.sack.rpgroll.traders.contract.ContractService.Notice;
import com.sack.rpgroll.traders.contract.ContractService.Status;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.FakeQuests;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.storage.ContractRow;
import com.sack.rpgroll.traders.storage.ContractState;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.storage.MailRow;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class ContractServiceTest {

    static final UUID ANA = new UUID(0, 1);
    static final UUID BOB = new UUID(0, 2);
    static final Target FARMER = Target.trader("farmer");
    static final Target GOBLIN = Target.trader("cave_goblin");
    static final Target GUILD = Target.faction("gremio_subterraneo");
    static final Duration DAY = Duration.ofDays(1);

    /** Todo cabe siempre en el tablero; en "otro" solo está el saco. */
    static final String YAML = """
            boards:
              campo: { daily: 7, weekly: 0, templates: [saco, caza, pan, vip, lejos, raro] }
              otro: { daily: 7, weekly: 0, templates: [saco] }
            templates:
              saco: { type: DELIVERY, duration: 24h, variants: { v: { name: Saco, item: wheat, amount: 32,
                reward: { money: 60, items: [{ item: emerald, amount: 2 }], reputation: { farmer: 8 } } } } }
              caza: { type: HUNT, duration: 24h, variants: { v: { name: Caza, entity: ZOMBIE, amount: 10,
                reward: { money: 40, items: [{ item: emerald, amount: 1 }], reputation: { farmer: 8, cave_goblin: -2 } } } } }
              pan: { type: CRAFT, duration: 48h, cooldown: 3d, variants: { v: { name: Pan, item: bread, amount: 5,
                reward: { money: 10 } } } }
              vip: { type: HUNT, duration: 24h, requires: { reputation: { gremio_subterraneo: neutral }, permission: a.b },
                variants: { v: { name: Vip, entity: ZOMBIE, amount: 1, reward: { money: 1 } } } }
              lejos: { type: EXPLORE, duration: 24h, variants: { v: { name: Lejos, region: r, reward: { money: 1 } } } }
              raro: { type: DELIVERY, duration: 24h, variants: { v: { name: Raro, item: wheat, amount: 1,
                reward: { items: [{ item: 'item:gema', amount: 1 }] } } } }
            """;

    final Shop shop = new Shop();
    final FakeCurrency money = new FakeCurrency();
    CurrencyAdapter currency = money;
    final Map<UUID, FakeInventory> inventories = Map.of(ANA, new FakeInventory(), BOB, new FakeInventory());
    final FakeInventory inv = inventories.get(ANA);
    final FakeQuests quests = new FakeQuests();
    final List<Notice> notices = new ArrayList<>();
    ContractSettings settings = Settings.contracts(YAML);
    ContractService service = restart();

    ContractService restart() {
        ContractService s = new ContractService(shop.store, shop.clock, ZoneOffset.UTC, () -> settings, shop.reputation,
                (player, permission) -> shop.permissions.contains(permission), shop.transactions(money, 0).exchange(),
                FakeItems.factory(), () -> currency, inventories::get, notices::add);
        s.load();
        s.link(quests);
        return s;
    }

    BoardDef campo() {
        return settings.boards().get("campo");
    }

    ContractOutcome accept(String contract) {
        return service.accept(ANA, campo(), contract);
    }

    BoardOffer offer(String contract) {
        return service.board(ANA, campo()).stream().filter(o -> o.offer().contract().id().equals(contract)).findFirst()
                .orElseThrow();
    }

    ContractRow row(String contract) {
        return shop.store.contracts.get(ANA + "|" + contract);
    }

    void kill(String contract) { // lo que hace Quests al completar: quita la activa, apunta la fecha y avisa
        String quest = "traders_" + contract;
        quests.progress.remove(FakeQuests.key(ANA, quest));
        quests.completed.put(FakeQuests.key(ANA, quest), shop.clock.millis());
        service.completed(ANA, quest);
    }

    // ---- aceptar

    @Test
    void acceptingAMissionStartsItOnce() {
        assertEquals(Status.AVAILABLE, offer("caza_v").status());
        assertEquals(ContractOutcome.SUCCESS, accept("caza_v"));
        long now = shop.clock.millis();
        assertEquals(new ContractRow(ANA, "caza_v", "campo", ContractState.ACTIVE, now, now + DAY.toMillis(), 0),
                row("caza_v"));
        assertEquals(List.of("start traders_caza_v"), quests.calls);
        assertEquals(Status.ACTIVE, offer("caza_v").status());
        assertEquals(ContractOutcome.ALREADY, accept("caza_v"));
        assertEquals(1, quests.calls.size());
        assertEquals(Status.AVAILABLE, service.board(BOB, campo()).stream()
                .filter(o -> o.offer().contract().id().equals("caza_v")).findFirst().orElseThrow().status());
    }

    @Test
    void countingThemOnlyReads() {
        assertEquals(0, service.activeCount(ANA));
        accept("caza_v");
        accept("saco_v");
        assertEquals(2, service.activeCount(ANA));
        assertEquals(0, service.activeCount(BOB));
        kill("caza_v");
        assertEquals(1, service.activeCount(ANA));
        shop.clock.advance(DAY.multipliedBy(2));
        assertEquals(1, service.activeCount(ANA)); // vencido, pero contar no lo cierra
        assertEquals(ContractState.ACTIVE, row("saco_v").state());
    }

    @Test
    void aDeliveryDoesNotTouchQuests() {
        assertEquals(ContractOutcome.SUCCESS, accept("saco_v"));
        assertEquals(List.of(), quests.calls);
    }

    @Test
    void noMoreThanTheMaximum() {
        shop.permissions.add("a.b");
        shop.reputation.set(ANA, GUILD, 60);
        accept("saco_v");
        accept("caza_v");
        accept("vip_v");
        assertEquals(ContractOutcome.TOO_MANY, accept("pan_v"));
        assertNull(row("pan_v"));
    }

    @Test
    void whatIsNotOnTheBoard() {
        assertEquals(ContractOutcome.NOT_OFFERED, service.accept(ANA, settings.boards().get("otro"), "caza_v"));
        assertEquals(ContractOutcome.NOT_OFFERED, accept("nada_v"));
    }

    @Test
    void levelsAndPermission() {
        assertEquals(Status.LOCKED, offer("vip_v").status());
        assertEquals(List.of(new Need(GUILD, "neutral"), new Need(null, null)), offer("vip_v").missing());
        assertEquals(ContractOutcome.LOCKED, accept("vip_v"));
        shop.permissions.add("a.b");
        assertEquals(ContractOutcome.LOCKED, accept("vip_v"));
        shop.reputation.set(ANA, GUILD, 50);
        assertEquals(ContractOutcome.SUCCESS, accept("vip_v"));
    }

    @Test
    void oncePerPeriod() {
        accept("caza_v");
        kill("caza_v");
        assertEquals(Status.DONE, offer("caza_v").status());
        assertEquals(ContractOutcome.ALREADY, accept("caza_v"));
        shop.clock.advance(DAY);
        assertEquals(ContractOutcome.SUCCESS, accept("caza_v"));
    }

    @Test
    void cooldown() {
        accept("pan_v");
        kill("pan_v");
        shop.clock.advance(DAY);
        assertEquals(Status.COOLDOWN, offer("pan_v").status());
        assertEquals(shop.clock.now.plus(Duration.ofDays(2)), offer("pan_v").readyAt());
        assertEquals(ContractOutcome.COOLDOWN, accept("pan_v"));
        shop.clock.advance(Duration.ofDays(2));
        assertEquals(ContractOutcome.SUCCESS, accept("pan_v"));
    }

    @Test
    void onlyOneOfEachTemplate() {
        String two = YAML.replace("variants: { v: { name: Saco", "variants: { w: { name: Otro, item: wheat, amount: 1,"
                + " reward: { money: 1 } }, v: { name: Saco");
        settings = Settings.contracts(two);
        String today = service.board(ANA, campo()).stream().map(o -> o.offer().contract().id())
                .filter(id -> id.startsWith("saco")).findFirst().orElseThrow();
        String other = today.equals("saco_v") ? "saco_w" : "saco_v";
        long now = shop.clock.millis();
        shop.store.saveContract(new ContractRow(ANA, other, "campo", ContractState.ACTIVE, now, now + 1000, 0));
        service = restart();
        assertEquals(Status.BUSY, offer(today).status());
        assertEquals(ContractOutcome.ALREADY, accept(today));
    }

    @Test
    void exploringWhereYouAlreadyAre() {
        quests.there.add("lejos_v");
        assertEquals(ContractOutcome.ALREADY_THERE, accept("lejos_v"));
        assertNull(row("lejos_v"));
        quests.there.clear();
        assertEquals(ContractOutcome.SUCCESS, accept("lejos_v"));
    }

    @Test
    void whatTheServerCannotPay() {
        assertEquals(Status.UNAVAILABLE, offer("raro_v").status());
        assertEquals(ContractOutcome.UNAVAILABLE, accept("raro_v"));
        currency = new NoCurrency();
        assertEquals(ContractOutcome.UNAVAILABLE, accept("caza_v"));
    }

    @Test
    void withoutQuestsOnlyDeliveries() {
        service.link(ContractQuests.NONE);
        assertEquals(List.of("raro_v", "saco_v"), service.board(ANA, campo()).stream()
                .map(o -> o.offer().contract().id()).sorted().toList());
        assertEquals(ContractOutcome.NOT_OFFERED, accept("caza_v"));
        assertEquals(ContractOutcome.SUCCESS, accept("saco_v"));
    }

    @Test
    void withTheDatabaseDownNothingIsAccepted() {
        shop.store.down = true;
        assertEquals(ContractOutcome.STORAGE_UNAVAILABLE, accept("saco_v"));
        assertEquals(ContractOutcome.STORAGE_UNAVAILABLE, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(ContractOutcome.STORAGE_UNAVAILABLE, service.reroll(ANA, campo()));
    }

    // ---- entregar

    @Test
    void delivering() {
        accept("saco_v");
        inv.with("wheat", 31);
        assertEquals(ContractOutcome.MISSING_ITEMS, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(31, inv.get("wheat"));
        inv.with("wheat", 9);
        assertEquals(32, service.active(ANA).getFirst().progress());
        assertEquals(ContractOutcome.SUCCESS, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(ContractOutcome.NOT_OFFERED, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(8, inv.get("wheat"));
        assertEquals(2, inv.get("emerald"));
        assertEquals(60, money.of(ANA));
        assertEquals(8, shop.reputation.points(ANA, FARMER));
        JournalRow journal = shop.store.journal.values().iterator().next();
        assertEquals(1, shop.store.journal.size());
        assertEquals("board:campo", journal.trader());
        assertEquals("saco_v", journal.trade());
        assertEquals(JournalState.COMMITTED, journal.state());
        assertEquals(ContractState.DONE, row("saco_v").state());
        assertEquals(List.of(new Notice(row("saco_v"), settings.contract("saco_v").orElseThrow(), false)), notices);
        assertEquals(List.of(), service.active(ANA));
    }

    @Test
    void onlyOnItsBoard() {
        accept("saco_v");
        inv.with("wheat", 32);
        assertEquals(ContractOutcome.WRONG_BOARD, service.deliver(ANA, "otro", "saco_v"));
        assertEquals(32, inv.get("wheat"));
    }

    @Test
    void theRoomLeftByWhatIsDeliveredCounts() {
        accept("saco_v");
        inv.with("wheat", 32).full = true;
        assertEquals(ContractOutcome.NO_SPACE, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(32, inv.get("wheat"));
        inv.full = false;
        inv.fitsOnlyInFreed = true;
        assertEquals(ContractOutcome.SUCCESS, service.deliver(ANA, "campo", "saco_v"));
    }

    @Test
    void withoutEconomyTheItemsComeBackAndItStaysActive() {
        accept("saco_v");
        inv.with("wheat", 32);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(ContractOutcome.UNAVAILABLE, service.deliver(ANA, "campo", "saco_v"));
        assertEquals(32, inv.get("wheat"));
        assertEquals(ContractState.ACTIVE, row("saco_v").state());
        assertEquals(0, shop.reputation.points(ANA, FARMER));
        money.forced = null;
        assertEquals(ContractOutcome.SUCCESS, service.deliver(ANA, "campo", "saco_v"));
    }

    // ---- completar

    @Test
    void completingPaysOnce() {
        accept("caza_v");
        kill("caza_v");
        kill("caza_v");
        assertEquals(40, money.of(ANA));
        assertEquals(1, inv.get("emerald"));
        assertEquals(8, shop.reputation.points(ANA, FARMER));
        assertEquals(-2, shop.reputation.points(ANA, GOBLIN));
        assertEquals(ContractState.DONE, row("caza_v").state());
        assertEquals(1, notices.size());
        assertFalse(notices.getFirst().mailed());
    }

    /** Un admin forzó la misión, o completó una entrega por la fuerza. */
    @Test
    void completingWithoutAContractPaysNothing() {
        kill("caza_v");
        service.completed(ANA, "otra_mision");
        accept("saco_v");
        service.completed(ANA, "traders_saco_v");
        assertEquals(0, money.of(ANA));
        assertEquals(ContractState.ACTIVE, row("saco_v").state());
    }

    @Test
    void aFullInventorySendsItToTheMailbox() {
        accept("caza_v");
        inv.full = true;
        kill("caza_v");
        assertEquals(40, money.of(ANA));
        assertEquals("EMERALDx1", FakeItems.describe(FakeItems.codec()
                .decode(shop.store.mail.values().iterator().next().items())));
        assertTrue(notices.getFirst().mailed());
    }

    @Test
    void withoutEconomyEverythingGoesToTheMailbox() {
        accept("caza_v");
        money.forced = CurrencyResult.UNAVAILABLE;
        kill("caza_v");
        assertEquals(0, inv.get("emerald"));
        assertEquals(1, shop.store.mail.size());
        MailRow mail = shop.store.mail.values().iterator().next();
        assertEquals(40, mail.money());
        assertEquals("EMERALDx1", FakeItems.describe(FakeItems.codec().decode(mail.items())));
        assertEquals(ContractState.DONE, row("caza_v").state());
        assertEquals(8, shop.reputation.points(ANA, FARMER));
        assertTrue(notices.getFirst().mailed());
    }

    @Test
    void whoeverArrivesBeforeTheTickIsPaid() {
        accept("caza_v");
        accept("saco_v");
        inv.with("wheat", 32);
        shop.clock.advance(DAY.plusSeconds(1));
        kill("caza_v");
        assertEquals(ContractOutcome.SUCCESS, service.deliver(ANA, "campo", "saco_v"));
        service.tick();
        assertEquals(100, money.of(ANA));
        assertEquals(16, shop.reputation.points(ANA, FARMER));
    }

    // ---- cerrar

    @Test
    void expiring() {
        accept("caza_v");
        service.joined(ANA);
        shop.clock.advance(DAY.minusMillis(1));
        service.tick();
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
        shop.clock.advance(Duration.ofMillis(1));
        service.tick();
        service.tick();
        assertEquals(ContractState.FAILED, row("caza_v").state());
        assertEquals(-4, shop.reputation.points(ANA, FARMER));
        assertEquals(0, shop.reputation.points(ANA, GOBLIN)); // lo que habría perdido no se le devuelve
        assertEquals("drop traders_caza_v", quests.calls.getLast());
        assertEquals(1, notices.size());
        kill("caza_v");
        assertEquals(0, money.of(ANA));
    }

    @Test
    void expiringWhileAway() {
        accept("caza_v");
        service.left(ANA);
        shop.clock.advance(Duration.ofDays(5));
        service.tick();
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
        service = restart();
        service.tick();
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
        service.joined(ANA);
        service.joined(ANA);
        assertEquals(ContractState.FAILED, row("caza_v").state());
        assertEquals(-4, shop.reputation.points(ANA, FARMER));
        assertEquals(1, notices.size());
    }

    @Test
    void abandoning() {
        accept("caza_v");
        accept("saco_v");
        assertEquals(ContractOutcome.SUCCESS, service.abandon(ANA, "caza_v"));
        assertEquals(ContractOutcome.NOT_OFFERED, service.abandon(ANA, "caza_v"));
        assertEquals(ContractOutcome.SUCCESS, service.abandon(ANA, "saco_v"));
        assertEquals(-8, shop.reputation.points(ANA, FARMER));
        assertEquals(List.of("start traders_caza_v", "drop traders_caza_v"), quests.calls);
        assertEquals(ContractState.ABANDONED, row("caza_v").state());
        assertEquals(ContractOutcome.ALREADY, accept("caza_v"));
    }

    @Test
    void abandoningWithTheQuestsCommand() {
        accept("caza_v");
        quests.progress.clear();
        service.tick();
        assertEquals(ContractState.ABANDONED, row("caza_v").state());
        assertEquals(-4, shop.reputation.points(ANA, FARMER));
    }

    @Test
    void aTemplateErasedWithPeopleOnIt() {
        accept("caza_v");
        accept("saco_v");
        settings = Settings.contracts("boards: { campo: { templates: [] } }");
        service.tick();
        assertEquals(ContractState.CANCELLED, row("caza_v").state());
        assertEquals(ContractState.CANCELLED, row("saco_v").state());
        assertEquals(0, shop.reputation.points(ANA, FARMER));
        assertTrue(quests.calls.contains("drop traders_caza_v"));
        assertNull(notices.getFirst().contract());
        settings = Settings.contracts(YAML);
        assertEquals(ContractOutcome.SUCCESS, accept("caza_v")); // vuelve a estar: no cuenta como hecha
    }

    @Test
    void aTemplateChangedWithPeopleOnIt() {
        accept("caza_v");
        long deadline = row("caza_v").deadline();
        settings = Settings.contracts(YAML.replace("money: 40", "money: 90").replace("HUNT, duration: 24h", "HUNT, duration: 1h"));
        shop.clock.advance(Duration.ofHours(2));
        service.tick();
        assertEquals(deadline, row("caza_v").deadline());
        kill("caza_v");
        assertEquals(90, money.of(ANA));
    }

    @Test
    void withoutQuestsAnExpiredMissionIsNotPunished() {
        accept("caza_v");
        service = restart();
        service.link(ContractQuests.NONE);
        service.joined(ANA);
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
        shop.clock.advance(DAY);
        service.tick();
        assertEquals(ContractState.CANCELLED, row("caza_v").state());
        assertEquals(0, shop.reputation.points(ANA, FARMER));
    }

    // ---- volver a entrar

    /** Se fue la luz: Quests no guardó que la tenía. El contrato sigue, desde cero. */
    @Test
    void aMissionQuestsForgotStartsAgain() {
        accept("caza_v");
        quests.progress.clear();
        service = restart();
        service.joined(ANA);
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
        assertEquals(2, quests.calls.stream().filter("start traders_caza_v"::equals).count());
        assertEquals(0, shop.reputation.points(ANA, FARMER));
    }

    /** Quests guardó que la completó y nuestra fila no llegó a la base: ya se pagó. */
    @Test
    void aMissionAlreadyCompletedIsNotPaidAgain() {
        accept("caza_v");
        quests.progress.clear();
        quests.completed.put(FakeQuests.key(ANA, "traders_caza_v"), row("caza_v").acceptedAt() + 5);
        service = restart();
        service.joined(ANA);
        assertEquals(ContractState.DONE, row("caza_v").state());
        assertEquals(0, money.of(ANA));
        assertEquals(List.of(), notices);
    }

    @Test
    void oneCompletedBeforeAcceptingDoesNotCount() {
        quests.completed.put(FakeQuests.key(ANA, "traders_caza_v"), shop.clock.millis() - 5);
        accept("caza_v");
        quests.progress.clear();
        service = restart();
        service.joined(ANA);
        assertEquals(ContractState.ACTIVE, row("caza_v").state());
    }

    @Test
    void missionsWithoutAContractAreDropped() {
        quests.progress.put(FakeQuests.key(ANA, "traders_caza_v"), 3);
        service.joined(ANA);
        assertEquals(List.of("drop traders_caza_v"), quests.calls);
    }

    @Test
    void missionsArePublishedAfterAReload() {
        service.publish();
        assertTrue(quests.published.contains("caza_v"));
        settings = Settings.contracts("boards: { campo: { templates: [] } }");
        service.publish();
        assertEquals(List.of(), quests.published);
    }

    @Test
    void progressIsWhatQuestsSays() {
        accept("caza_v");
        quests.progress.put(FakeQuests.key(ANA, "traders_caza_v"), 7);
        assertEquals(7, service.active(ANA).getFirst().progress());
    }

    // ---- volver a sortear

    static ContractSettings many() {
        StringBuilder yaml = new StringBuilder("boards: { b: { daily: 2, weekly: 0, templates: [a, b, c, d, e, f, g, h] } }\n"
                + "templates:\n");
        for (String id : "a b c d e f g h".split(" ")) {
            yaml.append("  ").append(id).append(": { type: DELIVERY, duration: 24h, variants: { v: { name: n, item: wheat,")
                    .append(" amount: 1, reward: { money: 1 } } } }\n");
        }
        return Settings.contracts(yaml.toString());
    }

    List<String> offered(UUID player) {
        return service.board(player, settings.boards().get("b")).stream().map(o -> o.offer().contract().id()).toList();
    }

    @Test
    void rerolling() {
        settings = many();
        BoardDef b = settings.boards().get("b");
        List<String> first = offered(ANA);
        money.balance.put(ANA, 49.0);
        assertEquals(ContractOutcome.INSUFFICIENT_FUNDS, service.reroll(ANA, b));
        assertEquals(first, offered(ANA));
        assertEquals(2, service.rerollsLeft(ANA, b));
        money.balance.put(ANA, 130.0);
        assertEquals(ContractOutcome.SUCCESS, service.reroll(ANA, b));
        assertEquals(80, money.of(ANA));
        assertNotEquals(first, offered(ANA));
        assertEquals(first, offered(BOB));
        service = restart();
        assertEquals(1, service.rerollsLeft(ANA, b));
        assertEquals(ContractOutcome.SUCCESS, service.reroll(ANA, b));
        assertEquals(ContractOutcome.NO_REROLLS, service.reroll(ANA, b));
        assertEquals(30, money.of(ANA));
        shop.clock.advance(DAY);
        assertEquals(2, service.rerollsLeft(ANA, b));
        assertEquals(offered(BOB), offered(ANA));
    }

    @Test
    void aFreeRerollDoesNotCallTheCurrency() {
        settings = Settings.contracts("reroll: { price: 0, per-day: 1 }\n" + YAML);
        assertEquals(ContractOutcome.SUCCESS, service.reroll(ANA, campo()));
        assertEquals(ContractOutcome.NO_REROLLS, service.reroll(ANA, campo()));
        assertEquals(List.of(), money.calls);
    }

    /** Lo aceptado y hecho hoy no se repite aunque el sorteo lo saque otra vez. */
    @Test
    void aRerollDoesNotPayTwice() {
        settings = Settings.contracts("reroll: { price: 0, per-day: 1 }\n" + YAML);
        accept("saco_v");
        inv.with("wheat", 64);
        service.deliver(ANA, "campo", "saco_v");
        service.reroll(ANA, campo());
        assertEquals(Status.DONE, offer("saco_v").status());
        assertEquals(ContractOutcome.ALREADY, accept("saco_v"));
    }

    @Test
    void whatNeedsCookingIsOnlyOfferedWithIt() {
        settings = Settings.contracts("""
                boards:
                  campo: { daily: 7, weekly: 0, templates: [sopa, sirve, huerto, saco] }
                templates:
                  sopa: { type: COOK, duration: 24h, variants: { v: { name: S, item: 'rpgcooking:tomato_soup', amount: 1, reward: { money: 1 } } } }
                  sirve: { type: DELIVERY, duration: 24h, variants: { v: { name: D, item: 'rpgcooking:pasta', amount: 1, reward: { money: 1 } } } }
                  huerto: { type: FARM, duration: 24h, variants: { v: { name: H, crop: 'rpgcooking:tomato', amount: 1, reward: { money: 1 } } } }
                  saco: { type: DELIVERY, duration: 24h, variants: { v: { name: T, item: wheat, amount: 1, reward: { money: 1 } } } }
                """);
        assertEquals(1, service.board(ANA, campo()).size());
        service.cooking(true);
        assertEquals(4, service.board(ANA, campo()).size());
    }
}
