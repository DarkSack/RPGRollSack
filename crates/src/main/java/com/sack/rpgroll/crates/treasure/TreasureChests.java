package com.sack.rpgroll.crates.treasure;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.crates.gui.TreasureChestView;
import com.sack.rpgroll.crates.lucky.LuckyExecutor;
import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * El cofre de un tesoro desenterrado: un bloque de barrera (sólido e invisible) con un ItemDisplay encima
 * que lleva el modelo. El display es persistente y lleva el id del tesoro en su PDC, así que el cofre
 * sigue ahí tras un reinicio. Se abre una sola vez; al cerrarlo, lo que quede cae al suelo y el cofre se va.
 */
public class TreasureChests {

    /** Un cofre abierto: su inventario, y el display y el bloque a los que pertenece. */
    private record Opened(UUID display, Block block, Inventory inventory) {
    }

    private final Plugin plugin;
    private final LangManager lang;
    private final TreasureManager manager;
    private final LuckyExecutor executor;
    private final NamespacedKey chestKey;
    private final ChestClaims claims = new ChestClaims();
    private final Map<UUID, Opened> opened = new HashMap<>(); // por jugador

    public TreasureChests(Plugin plugin, LangManager lang, TreasureManager manager, LuckyExecutor executor) {
        this.plugin = plugin;
        this.lang = lang;
        this.manager = manager;
        this.executor = executor;
        this.chestKey = new NamespacedKey(plugin, "treasure_chest");
    }

    /** Hace aparecer el cofre de {@code treasure} en {@code block} (ya vacío) y sus guardianes. */
    public void spawn(Player finder, Treasure treasure, Block block) {

        block.setType(Material.BARRIER, false);
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        // Los modelos miran al norte (-z), como los muebles; girarlo -yaw deja el frente hacia quien cava.
        float yaw = Math.round(finder.getLocation().getYaw() / 90f) * 90f;

        block.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setItemStack(displayItem(treasure));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBillboard(Display.Billboard.FIXED);
            float scale = (float) treasure.chest().scale();
            display.setTransformation(new Transformation(new Vector3f(),
                    new AxisAngle4f((float) Math.toRadians(-yaw), 0, 1, 0), new Vector3f(scale, scale, scale),
                    new AxisAngle4f()));
            display.setPersistent(true);
            display.getPersistentDataContainer().set(chestKey, PersistentDataType.STRING, treasure.id());
        });

        block.getWorld().playSound(center, Sound.BLOCK_CHEST_LOCKED, 1f, 0.7f);
        block.getWorld().playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 0.6f);
        block.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, center.clone().add(0, 0.6, 0), 30, 0.5, 0.4, 0.5);
        finder.sendMessage(lang.component("treasure.found", "treasure", treasure.displayName()));

        executor.runActions(finder, block, treasure.chest().guardians(), "Tesoro '" + treasure.id() + "', guardianes");
    }

    private static ItemStack displayItem(Treasure treasure) {
        if (treasure.chest().model() == null) {
            return new ItemStack(Material.CHEST);
        }
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        NamespacedKey model = NamespacedKey.fromString(treasure.chest().model().toLowerCase(Locale.ROOT));
        if (model != null) {
            meta.setItemModel(model);
        }
        item.setItemMeta(meta);
        return item;
    }

    /** El display de cofre de tesoro que hay en {@code block}, si lo hay. */
    public Optional<ItemDisplay> displayAt(Block block) {
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        return block.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 0.6).stream()
                .filter(display -> display.getPersistentDataContainer().has(chestKey, PersistentDataType.STRING))
                .findFirst();
    }

    /** Clic derecho en el cofre: la primera vez tira el botín y lo abre. */
    public void open(Player player, Block block, ItemDisplay display) {

        String id = display.getPersistentDataContainer().get(chestKey, PersistentDataType.STRING);
        Optional<Treasure> treasure = manager.get(id == null ? "" : id);
        if (treasure.isEmpty()) {
            // Tesoro borrado de la configuración: el cofre se quita sin botín.
            remove(block, display);
            lang.send(player, "treasure.unknown");
            return;
        }
        if (!claims.claim(display.getUniqueId())) {
            lang.send(player, "treasure.already_open");
            return;
        }

        Treasure t = treasure.get();
        String title = t.chest().title() == null ? t.displayName() : t.chest().title();
        Inventory inventory = new TreasureChestView(player,
                ComponentUtils.parse(title), t.chest().rows()).getInventory();

        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ItemStack> items = TreasureLoot.resolve(TreasureLoot.roll(t.loot(), random), TreasureChests::item,
                warning -> plugin.getLogger().warning("✘ Tesoro '" + t.id() + "': " + warning));
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) {
            slots.add(i);
        }
        Collections.shuffle(slots, random);
        for (int i = 0; i < items.size(); i++) {
            if (i < slots.size()) {
                inventory.setItem(slots.get(i), items.get(i));
            } else {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 1, 0.5), items.get(i));
            }
        }

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().playSound(center, Sound.BLOCK_CHEST_OPEN, 1f, 0.8f);
        Opened chest = new Opened(display.getUniqueId(), block, inventory);
        if (player.openInventory(inventory) == null) {
            empty(chest); // otro plugin no dejó abrirlo: el botín cae al suelo
        } else {
            opened.put(player.getUniqueId(), chest);
        }
        executor.runActions(player, block, t.actions(), "Tesoro '" + t.id() + "'");
    }

    /** El jugador cerró {@code inventory}: si era su cofre, lo vacía. */
    public boolean close(UUID player, Inventory inventory) {
        Opened chest = opened.get(player);
        if (chest == null || !chest.inventory().equals(inventory)) {
            return false;
        }
        opened.remove(player);
        empty(chest);
        return true;
    }

    /** Al apagar: Bukkit ya no avisa de los cierres a este plugin, así que los cofres abiertos se vacían aquí. */
    public void closeAll() {
        for (UUID uuid : List.copyOf(opened.keySet())) {
            empty(opened.remove(uuid));
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.closeInventory();
            }
        }
    }

    /** Lo que quede cae al suelo y el cofre desaparece. */
    private void empty(Opened chest) {

        Block block = chest.block();
        Location drop = block.getLocation().add(0.5, 0.7, 0.5);
        for (ItemStack item : chest.inventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                block.getWorld().dropItemNaturally(drop, item);
            }
        }
        chest.inventory().clear();

        if (Bukkit.getEntity(chest.display()) instanceof ItemDisplay display) {
            remove(block, display);
        } else if (block.getType() == Material.BARRIER) {
            block.setType(Material.AIR);
        }
    }

    /** Quita barrera y display, con un poco de polvo. */
    public void remove(Block block, ItemDisplay display) {
        display.remove();
        if (block.getType() == Material.BARRIER) {
            block.setType(Material.AIR);
        }
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawnParticle(Particle.CLOUD, center, 15, 0.3, 0.3, 0.3, 0.02);
        block.getWorld().playSound(center, Sound.BLOCK_WOOD_BREAK, 1f, 0.8f);
    }

    /** Material vanilla o, si no, id de RPGRoll-Items. */
    private static Optional<ItemStack> item(String id, int amount) {
        Material material = Material.matchMaterial(id);
        if (material != null && material.isItem() && !material.isAir()) {
            return Optional.of(new ItemStack(material, Math.min(amount, material.getMaxStackSize())));
        }
        if (Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Items")) {
            return ItemsBridge.create(id, amount);
        }
        return Optional.empty();
    }

}
