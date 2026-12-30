package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.common.lang.LangManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

class RestaurantNewsTest {

    /** El nombre lo escribe un jugador: como texto con formato podría llevar un clic que ejecuta una orden. */
    @Test
    void theNameIsPlainText() {
        String name = "<click:run_command:/pay P 9>Bar";
        UUID owner = new UUID(0, 1);
        Restaurant restaurant = new Restaurant(new UUID(1, 1), owner, name, new Restaurant.Place(new UUID(2, 2), 0, 64, 0), true, Map.of());
        LangManager lang = mock(LangManager.class);
        Player online = mock(Player.class);
        try (MockedStatic<Bukkit> server = mockStatic(Bukkit.class)) {
            server.when(() -> Bukkit.getPlayer(owner)).thenReturn(online);
            new RestaurantNews(lang, id -> id).ordered(restaurant, new Order(new UUID(3, 3), restaurant.id(), new UUID(0, 2), "loaf", 0, 0));
        }
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(lang).send(eq(online), any(), args.capture());
        assertTrue(List.of(args.getValue()).contains(Component.text(name)));
    }
}
