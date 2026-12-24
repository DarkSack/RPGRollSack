package com.sack.rpgroll.utilities.machine;

import net.kyori.adventure.text.Component;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Repairable;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Los encantamientos y el desgaste de un ítem real; aparte para probar las máquinas sin servidor. Un encantamiento es su
 * clave con namespace. Nada de aquí cambia la pila que recibe: las que devuelve son nuevas.
 */
public interface Gear {
    /** Los que lleva puestos. */
    Map<String, Integer> enchants(ItemStack s);

    /** Los que guarda un libro encantado. */
    Map<String, Integer> stored(ItemStack book);

    /** Un libro encantado sin datos de otros plugins. */
    boolean plainBook(ItemStack s);

    /** Si ese encantamiento es para ese ítem, sin mirar los que ya lleva. */
    boolean fits(String enchant, ItemStack s);

    boolean conflicts(String a, String b);

    /** El nivel más alto del juego; 0 si no existe. */
    int max(String enchant);

    boolean treasure(String enchant);

    boolean cursed(String enchant);

    /** Su nombre en el idioma del jugador. */
    Component name(String enchant);

    /** El mismo ítem con justo esos encantamientos. */
    ItemStack withEnchants(ItemStack s, Map<String, Integer> all);

    ItemStack book(String enchant, int level);

    int damage(ItemStack s);

    /** 0 si no se gasta. */
    int maxDamage(ItemStack s);

    ItemStack withDamage(ItemStack s, int damage);

    /** Si ese material repara ese ítem en un yunque. */
    boolean repairs(ItemStack s, ItemStack material);

    /** Si ese material repara algo. */
    boolean repairMaterial(ItemStack s);

    /** Si lleva datos de otro plugin. */
    boolean foreign(ItemStack s);

    Gear BUKKIT = new Gear() {
        private Set<Material> materials;

        private Enchantment of(String key) {
            NamespacedKey k = NamespacedKey.fromString(key);
            return k == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(k);
        }

        private Map<String, Integer> keys(Map<Enchantment, Integer> all) {
            Map<String, Integer> out = new LinkedHashMap<>();
            all.forEach((e, level) -> out.put(e.getKey().toString(), level));
            return out;
        }

        @Override public Map<String, Integer> enchants(ItemStack s) { return keys(s.getEnchantments()); }

        @Override public Map<String, Integer> stored(ItemStack book) {
            return book.getItemMeta() instanceof EnchantmentStorageMeta m ? keys(m.getStoredEnchants()) : Map.of();
        }

        @Override public boolean plainBook(ItemStack s) { return s.getType() == Material.ENCHANTED_BOOK && !foreign(s); }

        @Override public boolean fits(String enchant, ItemStack s) {
            Enchantment e = of(enchant);
            return e != null && e.canEnchantItem(s);
        }

        @Override public boolean conflicts(String a, String b) {
            Enchantment x = of(a);
            Enchantment y = of(b);
            return x != null && y != null && x.conflictsWith(y);
        }

        @Override public int max(String enchant) {
            Enchantment e = of(enchant);
            return e == null ? 0 : e.getMaxLevel();
        }

        @Override public boolean treasure(String enchant) {
            Enchantment e = of(enchant);
            return e != null && e.isTreasure();
        }

        @Override public boolean cursed(String enchant) {
            Enchantment e = of(enchant);
            return e != null && e.isCursed();
        }

        @Override public Component name(String enchant) {
            Enchantment e = of(enchant);
            return e == null ? Component.text(enchant) : e.description();
        }

        @Override public ItemStack withEnchants(ItemStack s, Map<String, Integer> all) {
            ItemStack out = s.clone();
            // Solo lo que cambia: reescribirlos todos movería el orden en que se leen
            enchants(s).keySet().stream().filter(k -> !all.containsKey(k)).forEach(k -> out.removeEnchantment(of(k)));
            all.forEach((k, level) -> {
                if (!level.equals(enchants(s).get(k))) out.addUnsafeEnchantment(of(k), level);
            });
            return out;
        }

        @Override public ItemStack book(String enchant, int level) {
            ItemStack out = new ItemStack(Material.ENCHANTED_BOOK);
            out.editMeta(EnchantmentStorageMeta.class, m -> m.addStoredEnchant(of(enchant), level, true));
            return out;
        }

        @Override public int damage(ItemStack s) { return s.getItemMeta() instanceof Damageable m ? m.getDamage() : 0; }

        @Override public int maxDamage(ItemStack s) {
            Integer max = s.getData(DataComponentTypes.MAX_DAMAGE); // también el que le pusiera otro plugin
            return max == null || s.hasData(DataComponentTypes.UNBREAKABLE) ? 0 : max;
        }

        @Override public ItemStack withDamage(ItemStack s, int damage) {
            ItemStack out = s.clone();
            out.editMeta(Damageable.class, m -> m.setDamage(damage));
            return out;
        }

        @Override public boolean repairs(ItemStack s, ItemStack material) { return s.isRepairableBy(material); }

        @Override public boolean repairMaterial(ItemStack s) {
            if (materials == null) {
                Set<Material> found = new HashSet<>();
                for (Material m : Material.values()) {
                    if (m.isLegacy() || !m.isItem() || m.getMaxDurability() == 0) continue;
                    Repairable r = m.getDefaultData(DataComponentTypes.REPAIRABLE);
                    if (r != null) r.types().values().forEach(k -> found.add(Material.matchMaterial(k.key().asString())));
                }
                materials = found;
            }
            return materials.contains(s.getType());
        }

        @Override public boolean foreign(ItemStack s) { return !s.getPersistentDataContainer().getKeys().isEmpty(); }
    };
}
