package com.sack.rpgroll.combat.weapon;

import com.sack.rpgroll.combat.model.Moveset;

import org.bukkit.Material;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Las armas cargadas y cómo se reconocen: marca propia, id de RPGRoll-Items, catalizador de RPGRoll-Magic y material,
 * en ese orden.
 */
public final class WeaponCatalog {

    private final Map<String, Weapon> byId = new LinkedHashMap<>();
    private final Map<String, Weapon> byItem = new HashMap<>();
    private final Map<String, Weapon> byCatalyst = new HashMap<>();
    private final Map<Material, Weapon> byMaterial = new EnumMap<>(Material.class);

    /** Reemplaza todo. Un arma cuya familia no existe se salta con un aviso. */
    public void load(Collection<Moveset> families, Collection<WeaponDef> weapons, Consumer<String> warn) {

        byId.clear();
        byItem.clear();
        byCatalyst.clear();
        byMaterial.clear();

        Map<String, Moveset> known = new HashMap<>();
        families.forEach(f -> known.put(f.id(), f));

        for (WeaponDef def : weapons) {
            Moveset family = known.get(def.family());
            if (family == null) {
                warn.accept("El arma «" + def.id() + "» se ignora: no existe la familia «" + def.family() + "».");
                continue;
            }
            Weapon weapon = new Weapon(def, family.withSpecial(def.attacks()));
            byId.put(def.id(), weapon);
            def.items().forEach(id -> claim(byItem, id, weapon, warn));
            def.catalysts().forEach(id -> claim(byCatalyst, id, weapon, warn));
            def.materials().forEach(m -> claim(byMaterial, m, weapon, warn));
        }
    }

    private static <K> void claim(Map<K, Weapon> index, K key, Weapon weapon, Consumer<String> warn) {
        Weapon first = index.putIfAbsent(key, weapon);
        if (first != null) {
            warn.accept("El arma «" + weapon.def().id() + "» no se queda con " + key + ": ya es de «"
                    + first.def().id() + "».");
        }
    }

    /** @param mark id de arma que Combat puso en el ítem; {@code itemsId} el de RPGRoll-Items; ambos pueden ser null */
    public Optional<Weapon> find(String mark, String itemsId, Material material) {
        return find(mark, itemsId, null, material);
    }

    /** @param catalystId el catalizador de RPGRoll-Magic, o null */
    public Optional<Weapon> find(String mark, String itemsId, String catalystId, Material material) {

        Weapon weapon = mark == null ? null : byId.get(mark);
        if (weapon == null && itemsId != null) {
            weapon = byItem.get(itemsId);
        }
        if (weapon == null && catalystId != null) {
            weapon = byCatalyst.get(catalystId);
        }
        if (weapon == null && material != null) {
            weapon = byMaterial.get(material);
        }
        return Optional.ofNullable(weapon);
    }

    public Optional<Weapon> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public List<Weapon> all() {
        return List.copyOf(byId.values());
    }
}
