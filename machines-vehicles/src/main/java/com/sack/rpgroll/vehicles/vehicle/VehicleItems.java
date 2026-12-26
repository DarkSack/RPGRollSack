package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Stats;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.def.Work;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
        return vehicle(def, UUID.randomUUID(), 0, def.battery(), 0);
    }

    public ItemStack of(Vehicle v) {
        return vehicle(v.def, v.id, v.energy, v.battery(), v.cargoUsed());
    }

    private ItemStack vehicle(VehicleDef def, UUID id, long energy, long battery, int stacks) {
        return item(def.id(), def.item(), def.tier(), List.of(
                lang.component("device." + def.id() + ".lore"),
                lang.component("item.energy", "stored", UtilitiesItems.number(energy), "capacity", UtilitiesItems.number(battery)),
                lang.component("item.cargo", "used", stacks), lang.component("item.place")), m -> {
            m.getPersistentDataContainer().set(VEHICLE, PersistentDataType.STRING, id.toString());
            m.setMaxStackSize(1);
        });
    }

    public ItemStack module(ModuleDef def) {
        List<Component> lore = new ArrayList<>();
        lore.add(lang.component("item.slot", "slot", lang.raw("slot." + def.slot().key()), "size", lang.raw("size." + def.size().name().toLowerCase(Locale.ROOT))));
        lore.add(lang.component("device." + def.id() + ".lore"));
        Work w = def.work();
        if (w != null && w.width() > 0) lore.add(lang.component("item.area", "width", w.width(), "height", Math.max(1, w.height())));
        if (w != null && w.boom() > 0) lore.add(lang.component("item.arm", "reach", String.format(Locale.ROOT, "%.1f", w.boom() + w.stick())));
        // Las cifras salen del YAML: si se cambian allí, cambian aquí
        Stats.KEYS.forEach((k, kind) -> {
            double x = def.stat(k, 0);
            if (!def.stats().containsKey(k) || kind == Stats.Kind.FLAG && x == 0 || kind == Stats.Kind.MUL && x == 1) return;
            lore.add(lang.component("stat." + k, "value", switch (kind) {
                case MUL -> String.format(Locale.ROOT, "%+d %%", Math.round((x - 1) * 100));
                case PART -> Math.round(x * 100) + " %";
                default -> x >= 1000 ? UtilitiesItems.number((long) x) : x == Math.rint(x) ? String.valueOf((long) x) : String.valueOf(x);
            }));
        });
        return item(def.id(), def.item(), def.tier(), lore, m -> { });
    }

    private ItemStack item(String id, String model, int tier, List<Component> lore, java.util.function.Consumer<ItemMeta> more) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(m -> {
            m.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, id);
            m.setItemModel(NamespacedKey.fromString(model));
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
