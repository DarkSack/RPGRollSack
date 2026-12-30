package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Lo que rodea a una estación del mundo: su bloque de abajo, el cielo, las recetas y los ítems de verdad. */
record StationEnv(Kitchen kitchen, Block block, Cooks cooks, Deliveries deliveries) implements StationLogic.Env<ItemStack> {

    /** Los pedidos en cadena, vistos desde una estación de ese mundo. */
    interface Deliveries {
        Deliveries NONE = new Deliveries() {
        };

        default StationLogic.Delivery deliver(World world, Ticket ticket, List<ItemStack> made) {
            return StationLogic.Delivery.NOBODY;
        }

        default StationLogic.Delivery giveBack(World world, Ticket ticket, String recipe, List<ItemStack> batch) {
            return StationLogic.Delivery.NOBODY;
        }
    }

    @Override
    public StationLogic.Delivery deliver(Ticket ticket, List<ItemStack> made) {
        return deliveries.deliver(block.getWorld(), ticket, made);
    }

    @Override
    public StationLogic.Delivery giveBack(Ticket ticket, String recipe, List<ItemStack> batch) {
        return deliveries.giveBack(block.getWorld(), ticket, recipe, batch);
    }

    /** Lo que deja un ítem de Minecraft al gastarse en una receta. */
    private static final Map<Material, String> VANILLA_VESSELS = Map.of(Material.HONEY_BOTTLE, "glass_bottle",
            Material.POTION, "glass_bottle", Material.DRAGON_BREATH, "glass_bottle", Material.MILK_BUCKET, "bucket",
            Material.WATER_BUCKET, "bucket", Material.LAVA_BUCKET, "bucket", Material.MUSHROOM_STEW, "bowl",
            Material.RABBIT_STEW, "bowl", Material.BEETROOT_SOUP, "bowl");

    @Override
    public Heat heat() {
        return kitchen.heat().apply(block.getRelative(BlockFace.DOWN));
    }

    @Override
    public boolean sun() {
        return block.getWorld().isDayTime() && block.getWorld().isClearWeather()
                && block.getRelative(BlockFace.UP).getLightFromSky() == 15;
    }

    /** Sin la receta o sin forma de crear lo que da, es como si no existiera: los ingredientes vuelven. */
    @Override
    public Optional<Recipe> recipe(String id) {
        return kitchen.content().recipe(id).filter(r -> kitchen.items().create(r.output(), 1).isPresent());
    }

    @Override
    public boolean pays(Recipe recipe, List<ItemStack> batch) {
        return pays(recipe, batch, kitchen.matcher()::ref) || pays(recipe, batch, kitchen.matcher()::paid);
    }

    private static boolean pays(Recipe recipe, List<ItemStack> batch, Function<ItemStack, Optional<ItemRef>> as) {
        Map<ItemRef, Integer> given = new HashMap<>();
        for (ItemStack item : batch) {
            Optional<ItemRef> ref = as.apply(item);
            if (ref.isEmpty()) {
                return false;
            }
            given.merge(ref.get(), item.getAmount(), Integer::sum);
        }
        return CookPlan.pays(recipe, given);
    }

    @Override
    public List<ItemStack> outputsOf(Recipe r, List<ItemStack> batch, ItemStack utensil, Hand hand) {
        return outputs(r, batch, tool(r, utensil), hand.points());
    }

    /** @param tool lo bueno que es el utensilio, de 0 a 1 */
    List<ItemStack> outputs(Recipe r, List<ItemStack> batch, double tool, double hand) {
        List<ItemStack> out = new ArrayList<>();
        Quality quality = QualityMath.quality(ingredients(r, batch), tool, hand);
        kitchen.items().fresh(r.output(), r.amount()).map(item -> kitchen.items().graded(item, quality)).ifPresent(out::add);
        if (r.byproduct() != null) {
            kitchen.items().fresh(r.byproduct(), r.byproductAmount()).ifPresent(out::add);
        }
        return out;
    }

    double tool(Recipe r, ItemStack utensil) {
        return QualityMath.tool(kitchen.content(), r.utensil() == null || utensil == null ? null : def(utensil).orElse(null));
    }

    /** Lo que valen de media, por cantidad. El recipiente no cuenta; si solo lleva agua, como lo común. */
    double ingredients(Recipe r, List<ItemStack> batch) {
        double worth = 0;
        int amount = 0;
        for (ItemStack item : batch) {
            if (r.vessel() == null || !kitchen.matcher().paid(item).equals(Optional.of(r.vessel()))) {
                worth += Qualities.of(item).worth * item.getAmount();
                amount += item.getAmount();
            }
        }
        return amount == 0 ? Quality.COMMON.worth : worth / amount;
    }

    @Override
    public ItemStack vesselOf(ItemStack item) {
        Optional<ItemRef> vessel = CookingItems.id(item).isPresent() ? def(item).map(CookItem::vessel)
                : Optional.ofNullable(VANILLA_VESSELS.get(item.getType())).map(id -> new ItemRef(ItemRef.VANILLA, id));
        return vessel.flatMap(ref -> kitchen.items().create(ref, item.getAmount())).orElse(null);
    }

    private Optional<CookItem> def(ItemStack item) {
        return CookingItems.id(item).flatMap(kitchen.content()::item);
    }

    @Override
    public boolean isUtensil(ItemStack item, String utensil) {
        return def(item).filter(d -> utensil.equals(d.utensil())).isPresent();
    }

    @Override
    public double speed(ItemStack utensil) {
        return def(utensil).map(CookItem::speed).orElse(1.0);
    }

    @Override
    public ItemStack wear(ItemStack utensil) {
        return CookingItems.damageUtensil(utensil, 1);
    }

    @Override
    public int amount(ItemStack item) {
        return item.getAmount();
    }

    @Override
    public ItemStack withAmount(ItemStack item, int amount) {
        ItemStack copy = item.clone();
        copy.setAmount(amount);
        return copy;
    }

    @Override
    public int maxStack(ItemStack item) {
        return item.getMaxStackSize();
    }

    @Override
    public boolean similar(ItemStack a, ItemStack b) {
        return a.isSimilar(b);
    }

    @Override
    public void finished(Running<ItemStack> running) {
        if (running.by() != null) {
            kitchen.content().recipe(running.recipe()).ifPresent(r -> cooks.finished(running.by(), r, running.outputs().getFirst(), running.hand()));
        }
    }
}
