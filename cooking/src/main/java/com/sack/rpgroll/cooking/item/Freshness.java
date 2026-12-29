package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntSupplier;

/** Cuánto dura la comida. El ítem guarda el día en que se hizo; lo que no lleva fecha no caduca. */
public final class Freshness {

    private static final NamespacedKey DAY = new NamespacedKey(CookingItems.NAMESPACE, "made_day");
    /** Lo que sale de aquí es seco, curado o molido. */
    private static final Set<StationKind> PRESERVING = EnumSet.of(StationKind.RACK, StationKind.EVAPORATOR, StationKind.SMOKER, StationKind.BARREL,
            StationKind.MILL);
    private static final Set<ItemRef> SEALED = Set.of(ItemRef.own("jar"), new ItemRef(ItemRef.VANILLA, "glass_bottle"));

    /** @param fridge cuántas veces más dura lo que se deja en el refrigerador */
    public record Rules(boolean enabled, int raw, int dish, int fridge) {

        public static Rules read(ConfigurationSection config) {
            return new Rules(config.getBoolean("preservation.enabled", false), days(config, "raw", 5), days(config, "dish", 10),
                    days(config, "fridge", 4));
        }

        private static int days(ConfigurationSection config, String key, int normal) {
            return Math.clamp(config.getInt("preservation." + key, normal), 1, 1000);
        }
    }

    private final ContentRegistry content;
    private final Rules rules;
    private final IntSupplier today;
    private final LangManager lang;

    /** @param today el día del mundo principal */
    public Freshness(ContentRegistry content, Rules rules, IntSupplier today, LangManager lang) {
        this.content = content;
        this.rules = rules;
        this.today = today;
        this.lang = lang;
    }

    /** Los días que dura; 0, siempre. */
    int life(CookItem item) {
        if (item.keeps() != null) {
            return item.keeps();
        }
        return switch (item.kind()) {
            case RAW -> rules.raw();
            case FOOD, DRINK, FEAST -> rules.dish();
            case PREP -> item.vessel() != null && SEALED.contains(item.vessel()) || content.producing(item.ref()).stream().findFirst()
                    .map(Recipe::station).filter(PRESERVING::contains).isPresent() ? 0 : rules.dish();
            default -> 0;
        };
    }

    private int life(ItemStack item) {
        return CookingItems.id(item).flatMap(content::item).map(this::life).orElse(0);
    }

    /** Le pone la fecha de hoy, si caduca. */
    public ItemStack stamp(ItemStack item) {
        int life = rules.enabled() ? life(item) : 0;
        return life == 0 ? item : date(item, today.getAsInt(), life);
    }

    private ItemStack date(ItemStack item, int day, int life) {
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        boolean dated = meta.getPersistentDataContainer().has(DAY, PersistentDataType.INTEGER);
        meta.getPersistentDataContainer().set(DAY, PersistentDataType.INTEGER, day);
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        if (dated && !lore.isEmpty()) {
            lore.removeLast(); // la fecha va siempre la última
        }
        lore.add(lang.component("fresh.until", "day", day + life - 1));
        meta.lore(lore);
        out.setItemMeta(meta);
        return out;
    }

    /** Los días que le quedan, 0 o menos si está pasado; vacío si no caduca. */
    public OptionalInt left(ItemStack item) {
        if (!rules.enabled() || item == null || !item.hasItemMeta()) {
            return OptionalInt.empty();
        }
        Integer day = item.getPersistentDataContainer().get(DAY, PersistentDataType.INTEGER);
        int life = day == null ? 0 : life(item);
        return life == 0 ? OptionalInt.empty() : OptionalInt.of(Math.min(life, day + life - today.getAsInt()));
    }

    public boolean spoiled(ItemStack item) {
        OptionalInt left = left(item);
        return left.isPresent() && left.getAsInt() <= 0;
    }

    /** Al salir del refrigerador: el tiempo que lleva hecho cuenta menos. */
    public ItemStack chilled(ItemStack item) {
        if (left(item).isEmpty()) {
            return item;
        }
        int now = today.getAsInt();
        int age = Math.max(0, now - item.getPersistentDataContainer().get(DAY, PersistentDataType.INTEGER));
        return age < 1 ? item : date(item, now - age / rules.fridge(), life(item));
    }
}
