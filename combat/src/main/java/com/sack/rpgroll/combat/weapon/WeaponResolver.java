package com.sack.rpgroll.combat.weapon;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/** Qué arma de Combat es un ítem. */
public final class WeaponResolver {

    /** La marca que RPGRoll-Items pone en sus ítems. Se lee sin compilar contra Items. */
    private static final NamespacedKey ITEMS_ID = new NamespacedKey("rpgroll-items", "item-id");
    /** La de los catalizadores de RPGRoll-Magic. */
    private static final NamespacedKey CATALYST_ID = new NamespacedKey("rpgrollmagic", "catalyst-id");

    private final WeaponCatalog catalog;
    private final NamespacedKey mark;

    public WeaponResolver(Plugin plugin, WeaponCatalog catalog) {
        this.catalog = catalog;
        this.mark = new NamespacedKey(plugin, "weapon");
    }

    public Optional<Weapon> find(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }
        var data = item.getPersistentDataContainer();
        return catalog.find(data.get(mark, PersistentDataType.STRING), data.get(ITEMS_ID, PersistentDataType.STRING),
                data.get(CATALYST_ID, PersistentDataType.STRING), item.getType());
    }

    public Optional<Weapon> held(Player player) {
        return find(player.getInventory().getItemInMainHand());
    }

    /** Si lleva en la otra mano un arma de la misma familia y la familia tiene combo doble. */
    public boolean dualWields(Player player, Weapon main) {
        return !main.family().dual().isEmpty() && find(player.getInventory().getItemInOffHand())
                .filter(w -> w.family().id().equals(main.family().id())).isPresent();
    }

    /** Si es un arma propia de Combat (de {@code /rpgcombat give}). */
    public boolean isOwn(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(mark,
                PersistentDataType.STRING);
    }

    NamespacedKey mark() {
        return mark;
    }
}
