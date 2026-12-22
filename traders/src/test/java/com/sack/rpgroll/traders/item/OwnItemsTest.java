package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

class OwnItemsTest {

    OwnItemSettings settings = Settings.items("""
            items:
              moneda: { kind: PLAIN, material: GOLD_NUGGET, name: "&eMoneda", lore: ["&7Vale 100."] }
              guia: { kind: CATALOG, material: BOOK, recipe: { shape: ["P", "B"], keys: { P: PAPER, B: BOOK }, amount: 2 } }
            """);
    final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() == Component.class
            ? Component.text("x") : null);
    final OwnItems own = new OwnItems(() -> settings, lang, Set.of("moneda")::contains, Stacks::blank);

    @Test
    void theMarkSaysWhichOneItIs() {
        ItemStack coin = own.create("moneda").orElseThrow();
        assertEquals(Material.GOLD_NUGGET, coin.getType());
        assertEquals(Optional.of("moneda"), OwnItems.id(coin));
        assertEquals(settings.items().get("moneda"), own.of(coin).orElseThrow());
        assertEquals(Optional.empty(), OwnItems.id(Stacks.plain(Material.GOLD_NUGGET, 1)));
        assertEquals(Optional.empty(), OwnItems.id(null));
        assertEquals(Optional.empty(), own.create("otra"));
        assertEquals(Set.of("moneda", "guia"), Set.copyOf(own.ids()));
    }

    /** Sin el dibujo en el paquete se vería el cubo negro y rosa. */
    @Test
    void onlyTheDrawnOnesHaveAModel() {
        verify(own.create("moneda").orElseThrow().getItemMeta()).setItemModel(new NamespacedKey("rpgroll_traders", "moneda"));
        verify(own.create("guia").orElseThrow().getItemMeta(), never()).setItemModel(any());
    }

    /** Uno ya repartido cuyo objeto se quitó del archivo: sigue marcado, pero no es nada. */
    @Test
    void theOnesNoLongerInTheFile() {
        ItemStack coin = own.create("moneda").orElseThrow();
        settings = Settings.items("");
        assertEquals(Optional.empty(), own.of(coin));
        assertEquals(Optional.of("moneda"), OwnItems.id(coin));
    }

    @Test
    void thePaperKnowsItsContract() {
        ContractDef contract = mock(ContractDef.class);
        when(contract.id()).thenReturn("saco_v");
        when(contract.name()).thenReturn("Un saco");
        ItemStack paper = own.paper(contract);
        assertEquals(Optional.of("saco_v"), OwnItems.contract(paper));
        assertEquals(Optional.empty(), OwnItems.contract(own.create("moneda").orElseThrow()));

        Inventory inventory = mock(Inventory.class);
        ItemStack[] contents = {null, paper, Stacks.plain(Material.PAPER, 1)};
        when(inventory.getContents()).thenReturn(contents);
        OwnItems.takePapers(inventory, "otro");
        verify(inventory, never()).setItem(eq(1), any());
        OwnItems.takePapers(inventory, "saco_v");
        verify(inventory).setItem(1, null);
        verify(inventory, never()).setItem(2, null);
    }

    @Test
    void theRecipesAreRemadeOnReload() {
        Server server = mock(Server.class);
        NamespacedKey key = new NamespacedKey("rpgroll-traders", "guia");
        var order = inOrder(server);
        // ShapedRecipe de verdad necesita el servidor.
        try (var made = mockConstruction(ShapedRecipe.class, (r, context) -> {
            assertEquals(key, context.arguments().get(0));
            assertEquals(2, ((ItemStack) context.arguments().get(1)).getAmount());
        })) {
            own.recipes(server);
            ShapedRecipe recipe = made.constructed().getFirst();
            order.verify(server).removeRecipe(key); // por si quedó de antes de un /reload
            order.verify(server).addRecipe(recipe);
            verify(recipe).shape("P", "B");
            verify(recipe).setIngredient('P', Material.PAPER);
            verify(recipe).setIngredient('B', Material.BOOK);
        }
        settings = Settings.items("");
        own.recipes(server);
        order.verify(server).removeRecipe(key);
        order.verifyNoMoreInteractions();
    }
}
