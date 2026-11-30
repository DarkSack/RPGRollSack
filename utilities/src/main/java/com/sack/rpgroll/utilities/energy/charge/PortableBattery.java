package com.sack.rpgroll.utilities.energy.charge;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * La batería portátil: un ítem, no un dispositivo. Su carga vive en la base ({@link ItemEnergyRepository}, donde se
 * registra como tipo cargable) por el UUID de {@code rpgroll_utilities:charge}, que se crea al darla; la lore enseña la
 * carga que vio la estación.
 */
public final class PortableBattery {
    public static final String ID = "battery_portable";
    static final NamespacedKey CHARGE_KEY = new NamespacedKey("rpgroll_utilities", "charge");

    private final LangManager lang;
    private final long capacity;
    /** La pila en blanco; las pruebas la cambian porque sin servidor no se crea un ItemStack. */
    private final Supplier<ItemStack> blank;

    public PortableBattery(LangManager lang, long capacity) {
        this(lang, capacity, () -> new ItemStack(Material.PAPER));
    }

    PortableBattery(LangManager lang, long capacity, Supplier<ItemStack> blank) {
        this.lang = lang;
        this.capacity = capacity;
        this.blank = blank;
    }

    public long capacity() {
        return capacity;
    }

    /**
     * Una batería nueva con su propia reserva (UUID nuevo en cada llamada: dar N son N llamadas); la fila se crea en
     * el primer volcado con carga (sin fila vale 0).
     */
    public ItemStack create() {
        ItemStack item = blank.get();
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, ID);
        meta.getPersistentDataContainer().set(CHARGE_KEY, PersistentDataType.STRING, UUID.randomUUID().toString());
        meta.setItemModel(new NamespacedKey("rpgroll_utilities", ID));
        meta.displayName(lang.component("item." + ID + ".name"));
        meta.setMaxStackSize(1); // la estación carga una sola en su ranura
        meta.lore(lore(0));
        item.setItemMeta(meta);
        return item;
    }

    /** Copia del ítem con la lore de carga al día. */
    public ItemStack withCharge(ItemStack item, long stored) {
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        meta.lore(lore(stored));
        out.setItemMeta(meta);
        return out;
    }

    private List<Component> lore(long stored) {
        return List.of(lang.component("item.device.charge", "stored", UtilitiesItems.number(stored),
                "capacity", UtilitiesItems.number(capacity)));
    }
}
