package com.sack.rpgroll.combat.weapon;

import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Cómo se hacen las armas propias: en la mesa de crafteo ({@code craft}) o mejorando otra en la de herrería ({@code forge}). */
public final class WeaponRecipes implements Listener {

    private final Plugin plugin;
    private final WeaponCatalog catalog;
    private final WeaponResolver resolver;
    private final WeaponItems items;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public WeaponRecipes(Plugin plugin, WeaponCatalog catalog, WeaponResolver resolver, WeaponItems items) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.resolver = resolver;
        this.items = items;
    }

    /** Quita las de antes y pone las del catálogo de ahora. */
    public void register() {

        registered.forEach(key -> Bukkit.removeRecipe(key, false));
        registered.clear();

        for (Weapon weapon : catalog.all()) {
            try {
                register(weapon);
            } catch (IllegalArgumentException e) { // un material sin ítem, como el agua: las demás recetas siguen
                plugin.getLogger().warning("El arma «" + weapon.def().id() + "» se queda sin receta: " + e.getMessage());
            }
        }
        Bukkit.updateRecipes();
        Bukkit.getOnlinePlayers().forEach(p -> p.discoverRecipes(registered));
    }

    private void register(Weapon weapon) {

        WeaponDef.Item def = weapon.def().item();
        if (def != null && def.craft() != null) {
            NamespacedKey key = new NamespacedKey(plugin, "craft/" + weapon.def().id());
            ShapedRecipe recipe = new ShapedRecipe(key, items.create(weapon));
            recipe.shape(def.craft().shape().toArray(String[]::new));
            def.craft().keys().forEach((letter, material) -> recipe.setIngredient(letter, plain(material)));
            add(key, recipe);
        }
        if (def != null && def.forge() != null) {
            Weapon base = catalog.get(def.forge().base()).orElseThrow(
                    () -> new IllegalArgumentException("no existe el arma «" + def.forge().base() + "»"));
            NamespacedKey key = new NamespacedKey(plugin, "forge/" + weapon.def().id());
            add(key, new SmithingTransformRecipe(key, items.create(weapon), plain(def.forge().template()),
                    new RecipeChoice.ExactChoice(items.create(base)), plain(def.forge().addition())));
        }
    }

    private void add(NamespacedKey key, Recipe recipe) {
        if (Bukkit.addRecipe(recipe, false)) {
            registered.add(key);
        }
    }

    /** El material pelado: un lingote de mitrilo de RPGRoll-Items no es hierro. */
    private static RecipeChoice plain(Material material) {
        return new RecipeChoice.ExactChoice(ItemStack.of(material));
    }

    /** El arma que sale de mejorar {@code base} con esos materiales. */
    static Optional<Weapon> forged(List<Weapon> weapons, String base, Material template, Material addition) {
        return weapons.stream().filter(w -> w.def().item() != null
                && new WeaponDef.Forge(base, template, addition).equals(w.def().item().forge())).findFirst();
    }

    /**
     * La receta registrada solo reconoce el arma recién hecha; aquí vale también gastada, encantada o con nombre. Sin
     * receta el evento salta igual.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onForge(PrepareSmithingEvent event) {
        SmithingInventory table = event.getInventory();
        ItemStack base = table.getInputEquipment();
        ItemStack template = table.getInputTemplate();
        ItemStack addition = table.getInputMineral();
        if (!resolver.isOwn(base) || !isPlain(template) || !isPlain(addition)) {
            return;
        }
        resolver.find(base).flatMap(w -> forged(catalog.all(), w.def().id(), template.getType(), addition.getType()))
                .ifPresent(w -> event.setResult(items.upgrade(base, w)));
    }

    private static boolean isPlain(ItemStack item) {
        return item != null && !item.isEmpty() && item.isSimilar(ItemStack.of(item.getType()));
    }

    /** Un arma propia no es el material del que está hecha: ni ingrediente, ni dos gastadas dan una espada de hierro. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        if (anyOwn(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Crafter crafter
                && anyOwn(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    private boolean anyOwn(ItemStack[] grid) {
        return Arrays.stream(grid).anyMatch(resolver::isOwn);
    }

    /** {@code /minecraft:reload} borra las recetas de los plugins. */
    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent event) {
        register();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipes(registered);
    }
}
