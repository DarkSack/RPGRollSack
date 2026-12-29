package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.chef.ChefCooks;
import com.sack.rpgroll.cooking.contest.ContestService;
import com.sack.rpgroll.cooking.crop.CropService;
import com.sack.rpgroll.cooking.crop.Greenhouses;
import com.sack.rpgroll.cooking.item.Bags;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.nutrition.NutritionService;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Problem;
import com.sack.rpgroll.cooking.restaurant.RestaurantService;
import com.sack.rpgroll.cooking.station.ChainService;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.StationService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Lo que usan los menús y el comando.
 *
 * @param cooks    lo que sabe hacer cada uno
 * @param cropIcon el dibujo de una etapa, como ítem
 * @param nutrition está desde el primer tick, cuando ya cargaron los demás módulos
 * @param serves   si los platos se sirven en las mesas
 * @param language el idioma de los nombres
 * @param reload   vuelve a leer la configuración y el contenido, y dice lo que está mal; con un archivo ilegible sigue el
 *                 contenido de antes
 * @param bags     lo que guardan las bolsas
 * @param chains   los pedidos de «Preparar todo»
 * @param restaurants y {@code contests} leen de la base al arrancar: hasta entonces no están disponibles
 */
public record CookingServices(StationService stations, CropService crops, ChefCooks cooks, Function<String, ItemStack> cropIcon, Supplier<NutritionService> nutrition,
        BooleanSupplier serves, LangManager lang, Supplier<String> language,
        Supplier<List<Problem>> reload, Bags bags, ChainService chains, RestaurantService restaurants, ContestService contests,
        Greenhouses greenhouses) {

    public static final String ADMIN = "rpgcooking.admin";

    public Kitchen kitchen() {
        return stations.kitchen();
    }

    public ContentRegistry content() {
        return kitchen().content();
    }

    /** Lo que lleva encima, por ingrediente. */
    Map<ItemRef, Integer> carried(Player player) {
        return kitchen().matcher().count(player.getInventory());
    }

    /** Lo que lleva encima y, si está en una cocina conectada, lo que hay en ella. */
    Map<ItemRef, Integer> around(Player player) {
        return stations.near(player).map(at -> stations.stock(player, at)).orElseGet(() -> carried(player));
    }

    /** El ítem, o una barrera si ya no se puede crear. */
    ItemStack item(ItemRef ref, int amount) {
        return kitchen().items().create(ref, Math.clamp(amount, 1, 99)).orElseGet(() -> ItemStack.of(Material.BARRIER));
    }

    public Component name(ItemRef ref) {
        return content().item(ref).<Component>map(i -> Component.text(i.name(language.get())))
                .orElseGet(() -> kitchen().items().create(ref, 1).map(ItemStack::effectiveName)
                        .orElseGet(() -> Component.text(ref.toString())));
    }

    Component name(StationKind station) {
        return name(ItemRef.own(station.id()));
    }

    /** El primero de ese tipo: «cuchillo de piedra» explica «cuchillo» sin otra lista de nombres. */
    public ItemRef utensil(String utensil) {
        return content().items().stream().filter(i -> utensil.equals(i.utensil())).findFirst().map(i -> i.ref())
                .orElse(ItemRef.own(utensil));
    }
}
