package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.Originals;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantEligibility;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import io.papermc.paper.entity.Shearable;
import io.papermc.paper.event.player.PlayerNameEntityEvent;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractCow;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Ambient;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Dolphin;
import org.bukkit.entity.Goat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Steerable;
import org.bukkit.entity.Turtle;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.potion.PotionEffect;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * Con un modelo de FreeMinecraftModels el cliente no ve al animal: el clic llega como un evento de FMM (hijo de
 * {@link PlayerInteractEntityEvent}) y el juego no hace nada con él. Aquí se hace lo que haría: ordeñar, esquilar,
 * dar de comer, atar, poner nombre… lanzando antes el evento de Bukkit de cada cosa, para que un plugin de terrenos
 * pueda impedirlo. También la comida propia de la variante ({@code food}), lleve modelo o no. Solo animales con variante; los
 * de RPGRoll-Ranching los lleva Ranching.
 */
public final class ModelClicks implements Listener {

    /** Por nombre, para no cargar clases de FMM si no está instalado. */
    private static final String FMM_EVENT = "com.magmaguy.freeminecraftmodels.api.ModeledEntityInteractEvent";
    private static final Set<Material> FISH = Set.of(Material.COD, Material.SALMON, Material.TROPICAL_FISH,
            Material.PUFFERFISH);
    private static final int LOVE_TICKS = 600;
    private static final int BRUSH_WEAR = 16;

    private final VariantRuntime runtime;
    private final Function<Material, ItemStack> items;
    private final Function<ItemStack, ItemStack> stews;

    /** @param stews el estofado sospechoso que sale de una flor; otra cosa, o {@code null}, si no es una flor */
    public ModelClicks(VariantRuntime runtime, Function<Material, ItemStack> items,
            Function<ItemStack, ItemStack> stews) {
        this.runtime = runtime;
        this.items = items;
        this.stews = stews;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {

        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof LivingEntity animal)
                || animal.isDead() || event.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        VariantDefinition variant = runtime.variantOf(animal)
                .filter(found -> found.fauna() || found.original()).orElse(null);
        if (variant == null || VariantEligibility.ranched(animal)) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (variant.original()) {
            // Antes de actuar: gastar la última etiqueta deja la mano vacía.
            boolean naming = hand.getType() == Material.NAME_TAG;
            if (nameOrLeash(player, animal) && act(player, animal, variant, hand)
                    && (animal.isLeashed() || naming && animal.customName() != null)) {
                Originals.keep(animal);
            }
            event.setCancelled(true);
            return;
        }
        boolean done = FMM_EVENT.equals(event.getClass().getName()) ? act(player, animal, variant, hand)
                : ownFood(player, animal, variant, hand);
        if (done) {
            event.setCancelled(true);
        }
    }

    /** Lo único que se le puede hacer a una original. Soltarla, solo quien la lleva. */
    static boolean nameOrLeash(Player player, LivingEntity animal) {
        Material held = player.getInventory().getItemInMainHand().getType();
        return held == Material.NAME_TAG || held == Material.LEAD
                || animal.isLeashed() && player.equals(animal.getLeashHolder());
    }

    /** @return si el clic ya está resuelto, también cuando otro plugin lo impidió */
    private boolean act(Player player, LivingEntity animal, VariantDefinition variant, ItemStack hand) {

        Material held = hand.getType();

        if (held == Material.NAME_TAG) {
            return name(player, animal, hand);
        }
        if (animal.isLeashed() && player.equals(animal.getLeashHolder())) {
            return untie(player, animal);
        }
        // Los que el juego no deja atar; la API no lo pregunta.
        if (held == Material.LEAD
                && !(animal instanceof Turtle || animal instanceof Panda || animal instanceof Ambient)) {
            return tie(player, animal, hand);
        }
        if (held == Material.SHEARS && animal instanceof Shearable shearable && shearable.readyToBeSheared()) {
            if (allowed(new PlayerShearEntityEvent(player, animal, hand, EquipmentSlot.HAND, List.of()))) {
                shearable.shear();
                wear(player, 1);
            }
            return true;
        }
        if (animal instanceof Steerable mount && mount.hasSaddle() && mount.getPassengers().isEmpty()) {
            if (held == Material.SHEARS) {
                return unsaddle(player, mount, hand);
            }
            if (!player.isSneaking() && !isFood(mount, variant, hand)) {
                mount.addPassenger(player);
                return true;
            }
        }
        if (animal instanceof Sheep sheep && held.name().endsWith("_DYE")) {
            return dye(player, sheep, hand);
        }

        boolean adult = !(animal instanceof Ageable ageable) || ageable.isAdult();
        if (adult && held == Material.BUCKET && (animal instanceof AbstractCow || animal instanceof Goat)) {
            return milk(player, animal, hand);
        }
        if (adult && animal instanceof MushroomCow cow && (held == Material.BOWL ? stew(player, cow, hand)
                : cow.getVariant() == MushroomCow.Variant.BROWN && flower(player, cow, hand))) {
            return true;
        }
        if (adult && held == Material.SADDLE && animal instanceof Steerable mount && !mount.hasSaddle()) {
            mount.setSaddle(true);
            // La misma que se puso, con su nombre, y que caiga siempre al morir (2, como en vanilla).
            mount.getEquipment().setItem(EquipmentSlot.SADDLE, hand.asOne());
            mount.getEquipment().setDropChance(EquipmentSlot.SADDLE, 2f);
            sound(mount, "entity." + variant.entityType().toLowerCase(Locale.ROOT) + ".saddle");
            spend(player, hand);
            return true;
        }
        if (adult && held == Material.BRUSH && animal instanceof Armadillo) {
            animal.getWorld().dropItemNaturally(animal.getLocation(), items.apply(Material.ARMADILLO_SCUTE));
            sound(animal, "entity.armadillo.brush");
            wear(player, BRUSH_WEAR);
            return true;
        }
        if (adult && FISH.contains(held) && animal instanceof Dolphin dolphin) {
            dolphin.setHasFish(true);
            sound(dolphin, "entity.dolphin.eat");
            spend(player, hand);
            return true;
        }
        return animal instanceof Animals eater && isFood(eater, variant, hand) && feed(player, eater, hand);
    }

    // ============ Comida ============

    private static boolean isFood(Animals animal, VariantDefinition variant, ItemStack hand) {
        Set<Material> own = variant.rules().food();
        return own.isEmpty() ? animal.isBreedItem(hand) : own.contains(hand.getType());
    }

    /** Sin modelo el juego ya da de comer; solo hay que cambiarle la comida. */
    private boolean ownFood(Player player, LivingEntity entity, VariantDefinition variant, ItemStack hand) {
        if (variant.rules().food().isEmpty() || !(entity instanceof Animals animal)) {
            return false;
        }
        return isFood(animal, variant, hand) ? feed(player, animal, hand) : animal.isBreedItem(hand);
    }

    private boolean feed(Player player, Animals animal, ItemStack hand) {

        if (!animal.isAdult()) {
            // Como en vanilla: cada bocado le quita un 10 % de lo que le falta.
            animal.setAge(Math.min(0, animal.getAge() - Math.min(-1, animal.getAge() / 10)));
            particles(animal, Particle.HAPPY_VILLAGER);
        } else if (animal.canBreed() && !animal.isLoveMode()) {
            EntityEnterLoveModeEvent event = new EntityEnterLoveModeEvent(animal, player, LOVE_TICKS);
            if (!allowed(event)) {
                return true;
            }
            animal.setLoveModeTicks(event.getTicksInLove());
            animal.setBreedCause(player.getUniqueId());
            particles(animal, Particle.HEART);
        } else {
            return false;
        }
        sound(animal, "entity.generic.eat");
        spend(player, hand);
        return true;
    }

    // ============ Correa y etiqueta ============

    private boolean tie(Player player, LivingEntity animal, ItemStack hand) {
        if (!animal.isLeashed() && allowed(new PlayerLeashEntityEvent(animal, player, player, EquipmentSlot.HAND))
                && animal.setLeashHolder(player)) {
            sound(animal, "item.lead.tied");
            spend(player, hand);
        }
        return true;
    }

    private boolean untie(Player player, LivingEntity animal) {
        PlayerUnleashEntityEvent event = new PlayerUnleashEntityEvent(animal, player, EquipmentSlot.HAND,
                player.getGameMode() != GameMode.CREATIVE);
        if (allowed(event)) {
            animal.setLeashHolder(null);
            sound(animal, "item.lead.untied");
            if (event.isDropLeash()) {
                animal.getWorld().dropItemNaturally(animal.getLocation(), items.apply(Material.LEAD));
            }
        }
        return true;
    }

    private boolean name(Player player, LivingEntity animal, ItemStack hand) {
        ItemMeta meta = hand.getItemMeta();
        Component written = meta == null ? null : meta.displayName();
        if (written == null) {
            return false;
        }
        PlayerNameEntityEvent event = new PlayerNameEntityEvent(player, animal, written, true);
        if (allowed(event)) {
            animal.customName(event.getName());
            if (event.isPersistent()) {
                animal.setRemoveWhenFarAway(false);
            }
            ModelsIntegration.rename(animal, event.getName());
            spend(player, hand);
        }
        return true;
    }

    // ============ Cubo, cuenco, silla y tinte ============

    private boolean milk(Player player, LivingEntity animal, ItemStack hand) {
        Location at = animal.getLocation();
        PlayerBucketFillEvent event = new PlayerBucketFillEvent(player, at.getBlock(), at.getBlock(), BlockFace.SELF,
                Material.BUCKET, items.apply(Material.MILK_BUCKET), EquipmentSlot.HAND);
        if (allowed(event)) {
            sound(animal, animal instanceof Goat ? "entity.goat.milk" : "entity.cow.milk");
            give(player, hand, event.getItemStack());
        }
        return true;
    }

    private boolean stew(Player player, MushroomCow cow, ItemStack hand) {
        boolean suspicious = cow.hasEffectsForNextStew();
        ItemStack stew = items.apply(suspicious ? Material.SUSPICIOUS_STEW : Material.MUSHROOM_STEW);
        if (suspicious && stew.getItemMeta() instanceof SuspiciousStewMeta meta) {
            cow.getEffectsForNextStew().forEach(effect -> meta.addCustomEffect(effect, true));
            stew.setItemMeta(meta);
            cow.clearEffectsForNextStew();
        }
        sound(cow, suspicious ? "entity.mooshroom.suspicious_milk" : "entity.mooshroom.milk");
        give(player, hand, stew);
        return true;
    }

    /** Qué da cada flor lo dice la receta del estofado, también las de un datapack. */
    private boolean flower(Player player, MushroomCow cow, ItemStack hand) {
        ItemStack stew = stews.apply(hand);
        if (stew == null || !(stew.getItemMeta() instanceof SuspiciousStewMeta meta)) {
            return false;
        }
        if (cow.hasEffectsForNextStew()) {
            particles(cow, Particle.SMOKE);
            return true;
        }
        for (PotionEffect effect : meta.getCustomEffects()) {
            cow.addEffectToNextStew(effect, true);
        }
        particles(cow, Particle.HAPPY_VILLAGER);
        sound(cow, "entity.mooshroom.eat");
        spend(player, hand);
        return true;
    }

    private boolean unsaddle(Player player, Steerable mount, ItemStack shears) {
        if (allowed(new PlayerShearEntityEvent(player, mount, shears, EquipmentSlot.HAND, List.of()))) {
            ItemStack saddle = mount.getEquipment().getItem(EquipmentSlot.SADDLE);
            mount.setSaddle(false);
            mount.getWorld().dropItemNaturally(mount.getLocation(), saddle);
            sound(mount, "item.saddle.unequip");
            wear(player, 1);
        }
        return true;
    }

    private boolean dye(Player player, Sheep sheep, ItemStack hand) {
        String held = hand.getType().name();
        DyeColor color = DyeColor.valueOf(held.substring(0, held.length() - "_DYE".length()));
        if (sheep.isSheared() || sheep.getColor() == color) {
            return false;
        }
        SheepDyeWoolEvent event = new SheepDyeWoolEvent(sheep, color, player);
        if (allowed(event)) {
            sheep.setColor(event.getColor());
            sound(sheep, "item.dye.use");
            spend(player, hand);
        }
        return true;
    }

    // ============ Piezas ============

    private static <E extends Event & Cancellable> boolean allowed(E event) {
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /** Cambia uno de la mano por {@code result}, que no se pierde con el inventario lleno. */
    private static void give(Player player, ItemStack hand, ItemStack result) {
        PlayerInventory inventory = player.getInventory();
        if (player.getGameMode() != GameMode.CREATIVE && hand.getAmount() == 1) {
            inventory.setItemInMainHand(result);
            return;
        }
        spend(player, hand);
        inventory.addItem(result).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }

    private static void spend(Player player, ItemStack hand) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
    }

    private static void wear(Player player, int amount) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.damageItemStack(EquipmentSlot.HAND, amount);
        }
    }

    private static void sound(LivingEntity animal, String sound) {
        animal.getWorld().playSound(animal.getLocation(), sound, 1f, 1f);
    }

    private static void particles(LivingEntity animal, Particle particle) {
        animal.getWorld().spawnParticle(particle, animal.getLocation().add(0, animal.getHeight(), 0), 5, 0.4, 0.3, 0.4);
    }
}
