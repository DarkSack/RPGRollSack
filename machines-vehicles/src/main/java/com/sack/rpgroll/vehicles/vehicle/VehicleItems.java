package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

/**
 * Los ítems de los vehículos y de los módulos. Cada vehículo lleva un UUID desde que se fabrica: lo que tiene dentro está en
 * la base, así que copiar el ítem no copia nada y la segunda copia no se puede colocar.
 */
public final class VehicleItems {
    private static final NamespacedKey VEHICLE = new NamespacedKey("rpgroll_vehicles", "vehicle");

    private final LangManager lang;
    private final Catalog catalog;

    public VehicleItems(LangManager lang, Catalog catalog) {
        this.lang = lang;
        this.catalog = catalog;
    }

    /** Uno nuevo, sin estrenar. */
    public ItemStack fresh(VehicleDef def) {
        return vehicle(def, UUID.randomUUID(), 0, 0);
    }

    public ItemStack of(Vehicle v) {
        return vehicle(v.def, v.id, v.energy, v.cargoUsed());
    }

    private ItemStack vehicle(VehicleDef def, UUID id, long energy, int stacks) {
        return item(def.id(), def.tier(), List.of(
                lang.component("item.energy", "stored", UtilitiesItems.number(energy), "capacity", UtilitiesItems.number(def.battery())),
                lang.component("item.cargo", "used", stacks), lang.component("item.place")), m -> {
            m.getPersistentDataContainer().set(VEHICLE, PersistentDataType.STRING, id.toString());
            m.setMaxStackSize(1);
        });
    }

    public ItemStack module(ModuleDef def) {
        return item(def.id(), def.tier(), List.of(lang.component("item.slot", "slot", lang.raw("slot." + def.slot().key())),
                lang.component("device." + def.id() + ".lore")), m -> { });
    }

    private ItemStack item(String id, int tier, List<Component> lore, java.util.function.Consumer<ItemMeta> more) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(m -> {
            m.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, id);
            m.setItemModel(new NamespacedKey("rpgroll_vehicles", id));
            m.displayName(lang.component("item.name", "name", UtilitiesItems.typeName(lang, id), "tier", tier));
            m.lore(lore);
            more.accept(m);
        });
        return item;
    }

    /** El UUID del vehículo de ese ítem, o null si no es uno. */
    public static UUID vehicleId(ItemStack s) {
        String id = read(s, VEHICLE);
        try {
            return id == null ? null : UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public VehicleDef vehicleOf(ItemStack s) {
        String id = read(s, UtilitiesItems.ID_KEY);
        return id == null ? null : catalog.vehicles().get(id);
    }

    public ModuleDef moduleOf(ItemStack s) {
        String id = read(s, UtilitiesItems.ID_KEY);
        return id == null ? null : catalog.modules().get(id);
    }

    private static String read(ItemStack s, NamespacedKey key) {
        return s == null || s.isEmpty() ? null : s.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }
}
