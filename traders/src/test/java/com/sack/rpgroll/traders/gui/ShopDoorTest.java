package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class ShopDoorTest {

    final Shop shop = new Shop();
    final LangManager lang = mock(LangManager.class);
    final Player player = mock(Player.class);
    final UUID id = UUID.randomUUID();
    final List<TraderVisit> opened = new ArrayList<>();
    final ShopDoor door = new ShopDoor(shop.reputation, lang, (p, visit) -> opened.add(visit));
    final TraderDef goblin = shop.registry.trader("cave_goblin").orElseThrow();

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Bob");
    }

    @Test
    void openGreetsCountsTheVisitAndOpens() {
        TraderVisit visit = new TraderVisit(goblin, UUID.randomUUID());
        door.enter(player, visit);
        assertEquals(List.of(visit), opened);
        assertEquals(2, shop.reputation.points(id, Target.trader("cave_goblin")));
        verify(lang).send(player, "trader.says", "trader", goblin.displayName(), "line",
                "&7¿Brilla algo en tu mochila, Bob?");
    }

    @Test
    void hostileIsTurnedAway() {
        shop.reputation.set(id, Target.faction("gremio_subterraneo"), -200);
        door.enter(player, new TraderVisit(goblin, null));
        assertEquals(List.of(), opened);
        assertEquals(0, shop.reputation.points(id, Target.trader("cave_goblin")));
        verify(lang).send(player, "trader.says", "trader", goblin.displayName(), "line", "&cNo trato con ladrones.");
        verify(lang, never()).send(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.contains("Brilla"));
    }

    @Test
    void onlyTheHostileAreRefused() {
        assertEquals(false, door.refuses(player, goblin));
        verify(lang, never()).send(any(), any(), any(Object[].class));
        shop.reputation.set(id, Target.trader("cave_goblin"), -200);
        assertEquals(true, door.refuses(player, goblin));
    }

    @Test
    void withoutAHostileLineThereIsAMessage() {
        TraderDef smith = shop.registry.trader("blacksmith").orElseThrow();
        shop.reputation.set(id, Target.trader("blacksmith"), -200);
        door.enter(player, new TraderVisit(smith, null));
        assertEquals(List.of(), opened);
        verify(lang).send(player, "trader.hostile", "trader", smith.displayName());
    }

    /** Un comerciante sin frases sigue abriendo. */
    @Test
    void withoutGreetingItJustOpens() {
        TraderDef quiet = new TraderDef("mudo", "Mudo", "oficio", null, 1, goblin.stock(), List.of(), null, Map.of(),
                goblin.body(), goblin.fallbackBody(), null, null);
        shop.put(quiet);
        door.enter(player, new TraderVisit(quiet, null));
        assertEquals(1, opened.size());
        verify(lang, never()).send(any(), any(), any(Object[].class));
    }
}
