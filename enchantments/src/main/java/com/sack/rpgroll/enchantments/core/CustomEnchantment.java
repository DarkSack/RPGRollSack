package com.sack.rpgroll.enchantments.core;

import com.sack.rpgroll.common.content.RPGContent;

import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Define un encantamiento personalizado completo: identidad, restricciones
 * de aplicación (rareza, categorías/materiales permitidos, conflictos,
 * niveles) y comportamiento (triggers, condiciones, probabilidad, efectos).
 * Puede provenir de un YAML en enchantments/ o registrarse por código vía
 * {@link EnchantmentManager#register(CustomEnchantment)}.
 */
public record CustomEnchantment(
        String id,
        String displayName,
        Rarity rarity,
        Set<EnchantCategory> categories,
        List<Material> allowedItems,
        int maxLevel,
        Map<Integer, Map<String, Double>> levelData,
        List<String> conflicts,
        Set<Trigger> triggers,
        List<String> conditions,
        double chance,
        List<EnchantEffect> effects,
        Extras extras) implements RPGContent {

    /**
     * Lo que se añadió después de los campos de siempre. {@code chance} es la fórmula de la
     * probabilidad (vacía: vale el número {@code chance} del encantamiento), {@code slots} las
     * ranuras donde funciona (vacío: las normales de ese ítem) y {@code abilities} las habilidades
     * además de la de la raíz.
     */
    public record Extras(List<String> description, String chance, String cooldown, Set<EquipmentSlot> slots,
                         List<Ability> abilities) {

        public static final Extras NONE = new Extras(null, null, null, null, null);

        public Extras {
            description = description == null ? List.of() : List.copyOf(description);
            chance = chance == null ? "" : chance.trim();
            cooldown = cooldown == null ? "" : cooldown.trim();
            slots = slots == null ? Set.of() : Set.copyOf(slots);
            abilities = abilities == null ? List.of() : List.copyOf(abilities);
        }
    }

    public CustomEnchantment(String id, String displayName, Rarity rarity, Set<EnchantCategory> categories,
            List<Material> allowedItems, int maxLevel, Map<Integer, Map<String, Double>> levelData,
            List<String> conflicts, Set<Trigger> triggers, List<String> conditions, double chance,
            List<EnchantEffect> effects) {
        this(id, displayName, rarity, categories, allowedItems, maxLevel, levelData, conflicts, triggers, conditions,
                chance, effects, Extras.NONE);
    }

    public CustomEnchantment {
        Objects.requireNonNull(id, "id no puede ser null");
        Objects.requireNonNull(displayName, "displayName no puede ser null");

        if (id.isBlank()) {
            throw new IllegalArgumentException("id no puede estar vacío");
        }

        if (maxLevel < 1) {
            throw new IllegalArgumentException("el encantamiento '" + id + "' necesita max-level >= 1");
        }

        extras = extras == null ? Extras.NONE : extras;
        effects = effects == null ? List.of() : List.copyOf(effects);

        if (effects.isEmpty() && extras.abilities().isEmpty()) {
            throw new IllegalArgumentException("el encantamiento '" + id + "' necesita al menos un efecto");
        }

        rarity = rarity == null ? Rarity.COMMON : rarity;
        categories = categories == null ? Set.of() : Set.copyOf(categories);
        allowedItems = allowedItems == null ? List.of() : List.copyOf(allowedItems);
        levelData = levelData == null ? Map.of() : Map.copyOf(levelData);
        conflicts = conflicts == null ? List.of() : List.copyOf(conflicts);
        triggers = triggers == null ? Set.of() : Set.copyOf(triggers);
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
        chance = chance <= 0 ? 100.0 : chance;
    }

    /** Datos numéricos definidos en "levels.&lt;nivel&gt;" para el nivel dado, o vacío si no hay. */
    public Map<String, Double> levelData(int level) {
        return levelData.getOrDefault(level, Map.of());
    }

    /**
     * Los datos que usa el juego para un nivel: los suyos o, si el YAML no lo escribe, los del nivel
     * definido más alto por debajo. Así subir {@code max-level} sin ampliar {@code levels} no deja el
     * nivel nuevo sin fuerza.
     */
    public Map<String, Double> dataFor(int level) {

        for (int i = level; i >= 1; i--) {
            Map<String, Double> data = levelData.get(i);
            if (data != null) {
                return data;
            }
        }

        return Map.of();
    }

    /** Todas las habilidades: la de la raíz (si tiene efectos) y las de {@code abilities}. */
    public List<Ability> allAbilities() {

        List<Ability> all = new ArrayList<>();

        if (!effects.isEmpty()) {
            all.add(new Ability(triggers, conditions,
                    extras.chance().isEmpty() ? String.valueOf(chance) : extras.chance(), extras.cooldown(), effects));
        }

        all.addAll(extras.abilities());
        return all;
    }

    public CustomEnchantment withExtras(Extras newExtras) {
        return new CustomEnchantment(id, displayName, rarity, categories, allowedItems, maxLevel, levelData, conflicts,
                triggers, conditions, chance, effects, newExtras);
    }

}
