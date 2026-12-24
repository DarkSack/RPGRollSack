package com.sack.rpgroll.crates.core;

import org.bukkit.Material;

/** Materiales que se pueden llevar en un inventario: con otro (WATER, AIR) no se puede crear el ítem. */
public final class ItemMaterials {

    private ItemMaterials() {
    }

    /** El material con ese nombre, o null si no existe o no es un ítem. */
    public static Material named(String name) {
        Material material = Material.matchMaterial(name.trim());
        return material == null || material.isAir() || !material.isItem() ? null : material;
    }

    /** {@code material}, o {@code fallback} si no es un ítem. */
    public static Material orElse(Material material, Material fallback) {
        return material.isItem() && !material.isAir() ? material : fallback;
    }
}
