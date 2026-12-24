package com.sack.rpgroll.enchantments.effect;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Efectos sobre el botín, la experiencia y los cultivos. */
class LootEffects {

    /** Un ítem recién soltado por un bloque tarda 10 ticks en poder recogerse; más es que alguien lo reserva. */
    private static final int NATURAL_PICKUP_DELAY = 10;

    /** {@code amount × multiplier}, con la parte decimal como probabilidad de uno más. */
    static int scaled(int amount, double multiplier, double roll) {
        double exact = amount * Math.max(0, multiplier);
        int whole = (int) exact;
        return roll < exact - whole ? whole + 1 : whole;
    }

    void multiplyDrops(EffectContext context, double multiplier) {

        if (context.event() instanceof EntityDeathEvent death && !(death.getEntity() instanceof Player)) {

            for (ItemStack drop : death.getDrops()) {
                // El equipo no se apila: es lo que llevaba puesto, no su botín.
                if (drop.getMaxStackSize() > 1) {
                    drop.setAmount(clamp(drop, multiplier));
                }
            }

        } else if (context.event() instanceof BlockDropItemEvent drops && canMultiply(drops.getBlockState())) {

            for (Item item : drops.getItems()) {

                ItemStack stack = item.getItemStack();

                if (stack.getType() != drops.getBlockState().getType()
                        && stack.getPersistentDataContainer().isEmpty()) {
                    stack.setAmount(clamp(stack, multiplier));
                    item.setItemStack(stack);
                }
            }
        }
    }

    private static int clamp(ItemStack stack, double multiplier) {
        return Math.max(1, Math.min(stack.getMaxStackSize(),
                scaled(stack.getAmount(), multiplier, ThreadLocalRandom.current().nextDouble())));
    }

    /**
     * Solo menas, cultivos maduros, hojas y amatista. Con cualquier otro bloque se podría poner, romper
     * y volver a poner (polvo de redstone, piedra luminosa, antorchas...) para sacar ítems de la nada.
     */
    static boolean canMultiply(BlockState state) {

        Material type = state.getType();
        String name = type.name();

        return name.endsWith("_ORE") || name.endsWith("_LEAVES") || type == Material.AMETHYST_CLUSTER
                || state.getBlockData() instanceof Ageable age && age.getAge() == age.getMaximumAge()
                && (Tag.CROPS.isTagged(type) || type == Material.NETHER_WART || type == Material.COCOA);
    }

    void multiplyExp(EffectContext context, double multiplier) {

        double roll = ThreadLocalRandom.current().nextDouble();

        if (context.event() instanceof EntityDeathEvent death) {
            death.setDroppedExp(scaled(death.getDroppedExp(), multiplier, roll));
        } else if (context.event() instanceof BlockBreakEvent broken) {
            broken.setExpToDrop(scaled(broken.getExpToDrop(), multiplier, roll));
        } else if (context.event() instanceof PlayerExpChangeEvent exp) {
            exp.setAmount(scaled(exp.getAmount(), multiplier, roll));
        } else if (context.event() instanceof PlayerFishEvent fish) {
            fish.setExpToDrop(scaled(fish.getExpToDrop(), multiplier, roll));
        }
    }

    void dropItem(Location where, String rawMaterial, int amount) {

        Material material = Material.matchMaterial(rawMaterial.trim());

        if (material != null && material.isItem() && !material.isAir() && amount > 0) {
            where.getWorld().dropItemNaturally(where, ItemStack.of(material,
                    Math.min(material.getMaxStackSize(), amount)));
        }
    }

    void dropHead(EffectContext context) {

        if (!(context.event() instanceof EntityDeathEvent death)) {
            return;
        }

        Material head = switch (death.getEntity().getType()) {
            case ZOMBIE -> Material.ZOMBIE_HEAD;
            case SKELETON -> Material.SKELETON_SKULL;
            case WITHER_SKELETON -> Material.WITHER_SKELETON_SKULL;
            case CREEPER -> Material.CREEPER_HEAD;
            case PIGLIN -> Material.PIGLIN_HEAD;
            case PLAYER -> Material.PLAYER_HEAD;
            default -> null;
        };

        if (head == null || death.getDrops().stream().anyMatch(drop -> drop.getType() == head)) {
            return;
        }

        ItemStack item = ItemStack.of(head);

        if (death.getEntity() instanceof Player victim && item.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(victim);
            item.setItemMeta(meta);
        }

        death.getDrops().add(item);
    }

    void telekinesis(EffectContext context) {

        Player player = context.player();

        if (context.event() instanceof BlockDropItemEvent drops) {

            for (Iterator<Item> it = drops.getItems().iterator(); it.hasNext();) {
                Item item = it.next();
                ItemStack rest = store(player, item.getItemStack());
                if (rest == null) {
                    it.remove();
                } else {
                    item.setItemStack(rest);
                }
            }

        } else if (context.event() instanceof EntityDeathEvent death && !(death.getEntity() instanceof Player)) {

            List<ItemStack> left = new ArrayList<>();

            for (ItemStack drop : death.getDrops()) {
                ItemStack rest = store(player, drop);
                if (rest != null) {
                    left.add(rest);
                }
            }

            death.getDrops().clear();
            death.getDrops().addAll(left);
        }
    }

    /** Lo que no cupo, o null si entró todo. */
    private static ItemStack store(Player player, ItemStack stack) {
        var rest = player.getInventory().addItem(stack.clone());
        return rest.isEmpty() ? null : rest.values().iterator().next();
    }

    /**
     * Recoge lo que hay cerca como si el jugador pasara por encima: avisa con el mismo evento (lo
     * respetan los filtros y las protecciones) y deja en paz lo reservado a otro o recién tirado.
     */
    void pickup(Player player, double radius) {

        if (!player.isOnline() || player.isDead()) {
            return;
        }

        for (Entity nearby : player.getNearbyEntities(radius, radius, radius)) {

            if (!(nearby instanceof Item item) || !item.isValid() || !item.canPlayerPickup()
                    || item.getPickupDelay() > NATURAL_PICKUP_DELAY
                    || item.getOwner() != null && !item.getOwner().equals(player.getUniqueId())) {
                continue;
            }

            ItemStack stack = item.getItemStack();
            ItemStack rest = roomLeft(player, stack);

            if (rest != null && rest.getAmount() == stack.getAmount()) {
                continue;
            }

            EntityPickupItemEvent event = new EntityPickupItemEvent(player, item, rest == null ? 0 : rest.getAmount());

            if (!event.callEvent() || !item.isValid()) {
                continue;
            }

            ItemStack left = store(player, item.getItemStack());

            if (left == null) {
                item.remove();
            } else {
                item.setItemStack(left);
            }
        }
    }

    /** Lo que sobraría al guardarlo, sin guardarlo todavía. */
    private static ItemStack roomLeft(Player player, ItemStack stack) {

        int left = stack.getAmount();

        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                left -= stack.getMaxStackSize();
            } else if (slot.isSimilar(stack)) {
                left -= Math.max(0, slot.getMaxStackSize() - slot.getAmount());
            }
        }

        return left <= 0 ? null : stack.asQuantity(left);
    }

    void keepItem(EffectContext context) {

        if (context.event() instanceof PlayerDeathEvent death && !death.getKeepInventory() && context.item() != null
                && death.getDrops().remove(context.item())) {
            death.getItemsToKeep().add(context.item());
        }
    }

    void grow(Player player, int radius, int count) {

        int reach = Math.max(1, Math.min(8, radius));
        Block center = player.getLocation().getBlock();
        List<Block> young = new ArrayList<>();

        for (int x = -reach; x <= reach; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -reach; z <= reach; z++) {
                    Block block = center.getRelative(x, y, z);
                    if (Tag.CROPS.isTagged(block.getType()) && block.getBlockData() instanceof Ageable age
                            && age.getAge() < age.getMaximumAge()) {
                        young.add(block);
                    }
                }
            }
        }

        for (int i = 0; i < count && !young.isEmpty(); i++) {

            Block block = young.remove(ThreadLocalRandom.current().nextInt(young.size()));
            BlockData data = block.getBlockData();
            Ageable age = (Ageable) data;
            age.setAge(age.getAge() + 1);

            BlockState next = block.getState();
            next.setBlockData(data);
            BlockGrowEvent event = new BlockGrowEvent(block, next);
            Bukkit.getPluginManager().callEvent(event);

            if (!event.isCancelled()) {
                next.update(true);
            }
        }
    }

}
