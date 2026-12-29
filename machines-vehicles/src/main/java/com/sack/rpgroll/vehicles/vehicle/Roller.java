package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;

/** El rodillo de pintar: lo que tiene elegido va en el propio ítem. */
public record Roller(LangManager lang) {
    public static final String ID = "road_roller";
    private static final NamespacedKey SET = new NamespacedKey("rpgroll_vehicles", "roller");
    private static final String ERASE = "ERASE";

    public ItemStack fresh() {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> {
            m.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, ID);
            m.setItemModel(new NamespacedKey("rpgroll_vehicles", ID));
            m.setMaxStackSize(1);
        });
        set(i, Marks.Stamp.ARROW, Marks.Paint.WHITE);
        return i;
    }

    public static boolean is(ItemStack i) { return i != null && i.getPersistentDataContainer().has(SET); }

    private static String[] read(ItemStack i) { return i.getPersistentDataContainer().getOrDefault(SET, PersistentDataType.STRING, "ARROW;WHITE").split(";"); }

    /** Lo que pinta; null = borra. */
    public static Marks.Stamp stamp(ItemStack i) { return read(i)[0].equals(ERASE) ? null : Marks.Stamp.valueOf(read(i)[0]); }

    public static Marks.Paint paint(ItemStack i) { return Marks.Paint.valueOf(read(i)[1]); }

    /** @param stamp null = borrar */
    public void set(ItemStack i, Marks.Stamp stamp, Marks.Paint paint) {
        String what = stamp == null ? "erase" : stamp.name().toLowerCase(Locale.ROOT);
        i.editMeta(m -> {
            m.getPersistentDataContainer().set(SET, PersistentDataType.STRING, (stamp == null ? ERASE : stamp.name()) + ";" + paint.name());
            m.itemName(lang.component("device." + ID + ".name"));
            m.lore(List.of(lang.component("roller.now", "mark", lang.raw("roller.mark_" + what), "color", lang.raw("roller.color_" + paint.name().toLowerCase(Locale.ROOT))),
                    lang.component("device." + ID + ".lore"), lang.component("roller.how")));
        });
    }
}
