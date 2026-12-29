package com.sack.rpgroll.cooking.integration;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.cooking.gui.CookingServices;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CookingRecipeSourceTest {

    @Test
    void everyRecipeWithItsNotes() {
        World world = new World();
        world.content = Bundled.get();
        // RecipeEntry pide isAir(), y el de un Material de verdad necesita el servidor.
        Material notAir = mock(Material.class);
        world.items = (ref, amount) -> {
            ItemStack item = Live.stack(ref, amount);
            when(item.getType()).thenReturn(notAir);
            when(item.clone()).thenReturn(item);
            return Optional.of(item);
        };
        LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() != String.class ? null
                : i.getArgument(0) + (i.getRawArguments()[1] instanceof Object[] o ? Arrays.toString(o) : ""));
        Collection<RecipeEntry> entries = new CookingRecipeSource(new CookingServices(world.service, null, null, null, null, null, lang, () -> "es", List::of, null, null, null, null, null)).recipes();
        assertEquals(178, entries.size());
        Map<String, RecipeEntry> byId = entries.stream().collect(Collectors.toMap(RecipeEntry::id, Function.identity()));

        RecipeEntry salt = byId.get("rpgroll-cooking:salt");
        assertEquals("rpgroll-cooking:evaporator", salt.station().id());
        assertEquals("Pila de evaporación", salt.station().name());
        assertEquals(0, salt.inputs().size());
        assertEquals("recipe.water[amount, 3]", salt.notes().getFirst());

        RecipeEntry soup = byId.get("rpgroll-cooking:tomato_soup");
        assertEquals(5, soup.inputs().size(), "cuatro ingredientes y los cuencos");
        assertEquals("recipe.utensil[item, Cucharón]", soup.notes().getFirst());
        assertEquals(Map.of(own("flour"), 2, own("bran"), 1),
                Live.count(byId.get("rpgroll-cooking:flour").outputs().toArray(ItemStack[]::new)));
    }
}
