package com.sack.rpgroll.combat.weapon;

import com.sack.rpgroll.common.content.RPGContent;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Qué ítem pelea como qué familia ({@code weapons/<id>.yml}).
 *
 * @param items     ids de RPGRoll-Items
 * @param catalysts ids de catalizador de RPGRoll-Magic
 * @param materials materiales vanilla
 * @param reach     multiplica el alcance de la familia; {@code damage}, {@code speed} y {@code stamina}, igual
 * @param item      el arma propia que crea {@code /rpgcombat give}, o null si solo reconoce ítems de otros
 * @param attacks   ataques especiales de la familia que esta arma cambia (armas especiales)
 */
public record WeaponDef(String id, String displayName, String family, Set<String> items, Set<String> catalysts,
        Set<Material> materials,
        double reach, double damage, double speed, double stamina, Item item, Map<AttackKind, AttackDef> attacks)
        implements RPGContent {

    /**
     * @param model  clave {@code item_model} del resource pack, o null para el aspecto del material
     * @param damage daño de ataque total, como lo enseña el tooltip
     * @param speed  velocidad de ataque total, como la enseña el tooltip
     * @param craft  su receta en la mesa de crafteo, o null
     * @param forge  la mejora de otra arma en la mesa de herrería que la da, o null
     */
    public record Item(Material material, String model, double damage, double speed, List<String> lore, Craft craft,
            Forge forge) {
    }

    /** @param shape de una a tres filas del mismo ancho; el espacio es un hueco */
    public record Craft(List<String> shape, Map<Character, Material> keys) {
    }

    /** @param base id del arma de Combat que se mejora */
    public record Forge(String base, Material template, Material addition) {
    }

    public WeaponDef {
        items = Set.copyOf(items);
        catalysts = Set.copyOf(catalysts);
        materials = Set.copyOf(materials);
        attacks = Map.copyOf(attacks);
    }
}
