package com.sack.rpgroll.cooking.nutrition;

import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NutritionListenerTest {

    private final Diner d = new Diner();
    private final NutritionListener listener = new NutritionListener(d.service);

    /** Mira lo comido el último y solo si nadie lo canceló. */
    @Test
    void cancelledDoesNothing() throws Exception {
        for (String method : List.of("onConsume", "onTired")) {
            Class<?> event = method.equals("onConsume") ? PlayerItemConsumeEvent.class : EntityExhaustionEvent.class;
            EventHandler handler = NutritionListener.class.getMethod(method, event).getAnnotation(EventHandler.class);
            assertTrue(handler.ignoreCancelled(), method);
            assertEquals(EventPriority.MONITOR, handler.priority(), method);
        }
        PlayerItemConsumeEvent e = mock(PlayerItemConsumeEvent.class);
        when(e.getPlayer()).thenReturn(d.player);
        org.bukkit.inventory.ItemStack taco = Diner.item("beef_taco");
        when(e.getItem()).thenReturn(taco);
        listener.onConsume(e);
        assertEquals(List.of("beef_taco"), d.profile().recent);
    }

    @Test
    void balancedTiresLess() {
        d.profile().bars = Nutrients.all(50);
        d.seconds(1);
        EntityExhaustionEvent e = new EntityExhaustionEvent(d.player, EntityExhaustionEvent.ExhaustionReason.SPRINT, 4);
        listener.onExhaustion(e);
        assertEquals(3.6f, e.getExhaustion(), 1e-6);
        listener.onTired(e);
        assertEquals(50 - 0.45, d.profile().bars.get(Nutrient.FAT), 1e-6);
    }

    @Test
    void onlyBeingFedHealsMore() {
        d.profile().bars = Nutrients.all(50);
        d.seconds(1);
        EntityRegainHealthEvent fed = new EntityRegainHealthEvent(d.player, 1, RegainReason.SATIATED);
        listener.onHeal(fed);
        assertEquals(1.15, fed.getAmount(), 1e-9);
        EntityRegainHealthEvent magic = new EntityRegainHealthEvent(d.player, 1, RegainReason.MAGIC_REGEN);
        listener.onHeal(magic);
        assertEquals(1, magic.getAmount());
        EntityRegainHealthEvent mob = new EntityRegainHealthEvent(mock(Zombie.class), 1, RegainReason.SATIATED);
        listener.onHeal(mob);
        assertEquals(1, mob.getAmount());
    }

    /** Quien no ha entrado del todo, o es un NPC con forma de jugador, no rompe nada. */
    @Test
    void strangers() {
        Player npc = mock(Player.class);
        when(npc.getUniqueId()).thenReturn(new java.util.UUID(5, 5));
        EntityExhaustionEvent e = new EntityExhaustionEvent(npc, EntityExhaustionEvent.ExhaustionReason.SPRINT, 4);
        listener.onExhaustion(e);
        listener.onTired(e);
        assertEquals(4, e.getExhaustion());
        d.service.eat(npc, Diner.item("beef_taco"));
        d.service.died(npc);
        d.service.quit(npc);
    }
}
