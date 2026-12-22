package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnItemDef.Loot;
import com.sack.rpgroll.traders.item.OwnItemDef.RecipeDef;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** {@code items.yml}: los objetos propios, por id. */
public record OwnItemSettings(Map<String, OwnItemDef> items) {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");

    /**
     * @param isItem   ¿se puede tener en la mano ese material? Como isBlock, Material solo responde con el servidor en marcha
     * @param isBlock  ¿se puede poner?
     * @param problems recibe cada objeto que se salta, y por qué
     */
    public static OwnItemSettings parse(ConfigurationSection c, Predicate<Material> isItem, Predicate<Material> isBlock,
                                        Consumer<String> problems) {
        Map<String, OwnItemDef> out = new LinkedHashMap<>();
        ConfigurationSection items = c.getConfigurationSection("items");
        for (String id : items == null ? Set.<String>of() : items.getKeys(false)) {
            try {
                out.put(id, item(id, items.getConfigurationSection(id), "items." + id, isItem, isBlock));
            } catch (IllegalArgumentException e) {
                problems.accept(e.getMessage() + ". Se salta.");
            }
        }
        return new OwnItemSettings(Collections.unmodifiableMap(out));
    }

    private static OwnItemDef item(String id, ConfigurationSection s, String path, Predicate<Material> isItem,
                                   Predicate<Material> isBlock) {
        if (!ID.matcher(id).matches()) {
            throw bad(path, "solo puede llevar letras minúsculas sin acentos, números, _ y -");
        }
        if (id.equals(OwnItems.CONTRACT_ID)) {
            throw bad(path, "es el nombre del papel de los encargos: usa otro");
        }
        if (s == null) {
            throw bad(path, "está vacío");
        }
        OwnKind kind;
        try {
            kind = OwnKind.valueOf(s.getString("kind", "PLAIN").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw bad(path + ".kind", "no existe: " + s.getString("kind"));
        }
        Material material = material(s.getString("material"), path + ".material", isItem);
        if (kind == OwnKind.COMPASS && material != Material.COMPASS) {
            throw bad(path + ".material", "tiene que ser COMPASS: es lo único que puede señalar un sitio");
        }
        if (kind.placeable() && !isBlock.test(material)) {
            throw bad(path + ".material", "tiene que ser un bloque");
        }
        if (kind == OwnKind.CHEST && material != Material.BARREL) {
            throw bad(path + ".material", "tiene que ser BARREL: guarda cosas y no se junta con el de al lado");
        }
        double discount = s.getDouble("discount", 0);
        if (kind == OwnKind.COUPON && !(discount > 0 && discount < 1)) {
            throw bad(path + ".discount", "debe estar entre 0 y 1 (0.20 = 20 %)");
        }
        int rolls = s.getInt("rolls", 1);
        if (rolls < 1 || rolls > 9) {
            throw bad(path + ".rolls", "debe estar entre 1 y 9");
        }
        List<Loot> loot = loot(s.getMapList("loot"), path + ".loot");
        if (kind == OwnKind.BAG && loot.isEmpty()) {
            throw bad(path + ".loot", "falta (la bolsa no daría nada)");
        }
        String board = s.getString("board");
        if (kind == OwnKind.BOARD && (board == null || board.isBlank())) {
            throw bad(path + ".board", "falta (qué tablero de contracts.yml abre)");
        }
        return new OwnItemDef(id, kind, material, s.getString("name", id), List.copyOf(s.getStringList("lore")), discount, rolls,
                loot, s.getStringList("rarities").stream().map(r -> r.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet()), board, recipe(s.getConfigurationSection("recipe"), path + ".recipe",
                isItem));
    }

    private static Material material(String raw, String path, Predicate<Material> isItem) {
        Material m = raw == null ? null : Material.matchMaterial(raw);
        if (m == null || !isItem.test(m)) {
            throw bad(path, raw == null ? "falta" : "no es un ítem de Minecraft: " + raw);
        }
        return m;
    }

    private static List<Loot> loot(List<Map<?, ?>> raw, String path) {
        List<Loot> out = new ArrayList<>();
        for (Map<?, ?> m : raw) {
            String where = path + "[" + (out.size() + 1) + "]";
            if (m.get("item") == null) {
                throw bad(where, "no dice qué item da");
            }
            int min = whole(m, "min", 1, where);
            int max = whole(m, "max", min, where);
            int weight = whole(m, "weight", 1, where);
            if (min < 1 || min > max || weight < 1) {
                throw bad(where, "necesita min de 1 o más, max igual o mayor, y weight de 1 o más");
            }
            try {
                out.add(new Loot(ItemRef.parse(m.get("item").toString()), min, max, weight));
            } catch (IllegalArgumentException e) {
                throw bad(where, e.getMessage());
            }
        }
        return List.copyOf(out);
    }

    private static int whole(Map<?, ?> m, String key, int def, String where) {
        Object value = m.get(key);
        if (value == null) {
            return def;
        }
        if (!(value instanceof Integer n)) {
            throw bad(where, key + " no es un entero: " + value);
        }
        return n;
    }

    private static RecipeDef recipe(ConfigurationSection s, String path, Predicate<Material> isItem) {
        if (s == null) {
            return null;
        }
        List<String> shape = List.copyOf(s.getStringList("shape"));
        if (shape.isEmpty() || shape.size() > 3 || shape.getFirst().isEmpty() || shape.getFirst().length() > 3
                || shape.stream().anyMatch(row -> row.length() != shape.getFirst().length())) {
            throw bad(path, "necesita shape con 1 a 3 filas del mismo largo, de 1 a 3 letras");
        }
        Map<Character, Material> keys = new HashMap<>();
        for (char letter : String.join("", shape).replace(" ", "").toCharArray()) {
            if (!keys.containsKey(letter)) {
                keys.put(letter, material(s.getString("keys." + letter), path + " (" + letter + ")", isItem));
            }
        }
        if (keys.isEmpty()) {
            throw bad(path, "no lleva ningún ingrediente");
        }
        int amount = s.getInt("amount", 1);
        if (amount < 1 || amount > 64) {
            throw bad(path, "necesita amount de 1 a 64");
        }
        return new RecipeDef(shape, Map.copyOf(keys), amount);
    }

    private static IllegalArgumentException bad(String path, String why) {
        return new IllegalArgumentException("items.yml: " + path + " " + why);
    }
}
