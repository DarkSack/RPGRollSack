package com.sack.rpgroll.crates.key;

import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.crates.core.Crate;
import com.sack.rpgroll.crates.core.ItemMaterials;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Crea llaves de crate y verifica si un ItemStack es la llave correcta
 * para un Crate específico. La verificación usa un tag en el
 * PersistentDataContainer del ítem — no el nombre ni el lore, que el
 * jugador podría falsificar con un yunque o un anvil renamer.
 */
public class CrateKeyItem {


    private final NamespacedKey crateIdTag;
    private final LangManager lang;

    public CrateKeyItem(Plugin plugin, LangManager lang) {
        this.crateIdTag = new NamespacedKey(plugin, "crate-key-id");
        this.lang = lang;
    }

    public ItemStack create(Crate crate, int amount) {

        ItemStack item = new ItemStack(ItemMaterials.orElse(crate.keyMaterial(), Material.TRIPWIRE_HOOK), amount);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(ComponentUtils.parse(crate.keyDisplayName()).decorate(TextDecoration.BOLD));

        List<Component> lore = new ArrayList<>();
        for (String line : crate.keyLore()) {
            lore.add(ComponentUtils.parse(line));
        }
        lore.add(lang.component("key.lore_open_hint"));
        meta.lore(lore);

        meta.getPersistentDataContainer().set(crateIdTag, PersistentDataType.STRING, crate.id());

        item.setItemMeta(meta);

        return item;
    }

    public Optional<String> getCrateId(ItemStack item) {

        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }

        String value = item.getItemMeta().getPersistentDataContainer().get(crateIdTag, PersistentDataType.STRING);

        return Optional.ofNullable(value);
    }

    public boolean isKeyFor(ItemStack item, String crateId) {
        return getCrateId(item).map(id -> id.equals(crateId)).orElse(false);
    }

}
