package com.sack.rpgroll.combat.model;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Map;

/**
 * Los movimientos de una familia de armas ({@code combos/<id>.yml}).
 *
 * @param comboWindow ticks tras un ataque en los que el siguiente clic sigue el combo
 * @param light       el combo normal; solo vacío en los arcos y ballestas, que no atacan con el clic izquierdo
 * @param dual        el combo con un arma de la familia en cada mano; vacío = usa el normal
 * @param special     los ataques que dependen del movimiento; el que falte cae al combo
 * @param swing       cómo mueve el brazo el cliente con las armas propias de Combat, o null para lo vanilla
 * @param guard       cómo bloquea, o null si no bloquea
 * @param ranged      cómo dispara, o null si no es un arco ni una ballesta
 */
public record Moveset(String id, String displayName, boolean twoHanded, int comboWindow, List<AttackDef> light,
        List<AttackDef> dual, Map<AttackKind, AttackDef> special, Swing swing, Guard guard, Ranged ranged)
        implements RPGContent {

    /** {@code type}: {@code whack} (corte) o {@code stab} (estocada). */
    public record Swing(String type, int duration) {
    }

    public Moveset {
        light = List.copyOf(light);
        dual = List.copyOf(dual);
        special = Map.copyOf(special);
        if (light.isEmpty() && ranged == null) {
            throw new IllegalArgumentException("la familia " + id + " no tiene combo ligero ni ranged");
        }
    }

    /** Sin guardia. */
    public Moveset(String id, String displayName, boolean twoHanded, int comboWindow, List<AttackDef> light,
                   List<AttackDef> dual, Map<AttackKind, AttackDef> special, Swing swing) {
        this(id, displayName, twoHanded, comboWindow, light, dual, special, swing, null, null);
    }

    /** Cuerpo a cuerpo, con o sin guardia. */
    public Moveset(String id, String displayName, boolean twoHanded, int comboWindow, List<AttackDef> light,
                   List<AttackDef> dual, Map<AttackKind, AttackDef> special, Swing swing, Guard guard) {
        this(id, displayName, twoHanded, comboWindow, light, dual, special, swing, guard, null);
    }

    /** El combo que toca: el doble si lleva dos armas y la familia lo tiene. */
    public List<AttackDef> combo(boolean dualWield) {
        return dualWield && !dual.isEmpty() ? dual : light;
    }

    /** El combo hasta el primer paso que pide más maestría que {@code level}; el primero sale siempre. */
    public List<AttackDef> combo(boolean dualWield, int level) {
        List<AttackDef> all = combo(dualWield);
        int open = 1;
        while (open < all.size() && all.get(open).unlockedAt(level)) {
            open++;
        }
        return all.subList(0, Math.min(open, all.size()));
    }

    /** La misma familia con estos ataques especiales cambiados (los de un arma especial). */
    public Moveset withSpecial(Map<AttackKind, AttackDef> changes) {
        if (changes.isEmpty()) {
            return this;
        }
        Map<AttackKind, AttackDef> merged = new java.util.EnumMap<>(AttackKind.class);
        merged.putAll(special);
        merged.putAll(changes);
        return new Moveset(id, displayName, twoHanded, comboWindow, light, dual, merged, swing, guard, ranged);
    }
}
