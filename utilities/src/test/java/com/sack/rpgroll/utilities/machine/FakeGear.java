package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.device.FakeStacks;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Ítems con encantamientos y desgaste sin servidor: van en el «tipo» de {@link FakeStacks}, separados por #. Por ejemplo
 * {@code IRON_SWORD#d=100#e=minecraft/sharpness,3#name}; un libro guarda los suyos igual.
 */
public final class FakeGear implements Gear {
    private static final Map<String, Integer> MAX = Map.of("minecraft:sharpness", 5, "minecraft:smite", 5, "minecraft:mending", 1,
            "minecraft:unbreaking", 3, "minecraft:protection", 4, "minecraft:fire_protection", 4, "minecraft:vanishing_curse", 1);
    private static final Set<Set<String>> RIVALS = Set.of(Set.of("minecraft:sharpness", "minecraft:smite"),
            Set.of("minecraft:protection", "minecraft:fire_protection"));

    final FakeStacks stacks;
    int max = 400;

    FakeGear(FakeStacks stacks) { this.stacks = stacks; }

    private String part(ItemStack s, String key) {
        return Arrays.stream(stacks.kind(s).split("#")).filter(p -> p.startsWith(key + "=")).map(p -> p.substring(key.length() + 1))
                .findFirst().orElse("");
    }

    private ItemStack with(ItemStack s, String key, String value) {
        StringBuilder out = new StringBuilder();
        for (String p : stacks.kind(s).split("#")) if (!p.startsWith(key + "=")) out.append(out.isEmpty() ? "" : "#").append(p);
        return stacks.of(value.isEmpty() ? out.toString() : out + "#" + key + "=" + value, s.getAmount());
    }

    private static boolean book(String kind) { return kind.startsWith("ENCHANTED_BOOK"); }

    private Map<String, Integer> read(ItemStack s) {
        Map<String, Integer> out = new TreeMap<>();
        for (String e : part(s, "e").split(";")) if (!e.isEmpty()) out.put(e.split(",")[0].replace('/', ':'), Integer.parseInt(e.split(",")[1]));
        return out;
    }

    static String write(Map<String, Integer> all) {
        StringBuilder out = new StringBuilder();
        new TreeMap<>(all).forEach((k, l) -> out.append(out.isEmpty() ? "" : ";").append(k.replace(':', '/')).append(',').append(l));
        return out.toString();
    }

    @Override public Map<String, Integer> enchants(ItemStack s) { return book(stacks.kind(s)) ? Map.of() : read(s); }
    @Override public Map<String, Integer> stored(ItemStack b) { return book(stacks.kind(b)) ? read(b) : Map.of(); }
    @Override public boolean plainBook(ItemStack s) { return book(stacks.kind(s)) && !foreign(s); }
    @Override public boolean fits(String e, ItemStack s) {
        boolean armor = stacks.kind(s).contains("CHESTPLATE");
        return switch (e) {
            case "minecraft:sharpness", "minecraft:smite" -> !armor;
            case "minecraft:protection", "minecraft:fire_protection" -> armor;
            default -> MAX.containsKey(e);
        };
    }
    @Override public boolean conflicts(String a, String b) { return RIVALS.stream().anyMatch(r -> !a.equals(b) && r.contains(a) && r.contains(b)); }
    @Override public int max(String e) { return MAX.getOrDefault(e, 0); }
    @Override public boolean treasure(String e) { return e.equals("minecraft:mending"); }
    @Override public boolean cursed(String e) { return e.endsWith("_curse"); }
    @Override public net.kyori.adventure.text.Component name(String e) { return net.kyori.adventure.text.Component.text(e); }
    @Override public ItemStack withEnchants(ItemStack s, Map<String, Integer> all) { return with(s, "e", write(all)); }
    @Override public ItemStack book(String e, int level) { return stacks.of("ENCHANTED_BOOK#e=" + write(Map.of(e, level)), 1); }
    @Override public int damage(ItemStack s) { return part(s, "d").isEmpty() ? 0 : Integer.parseInt(part(s, "d")); }
    @Override public int maxDamage(ItemStack s) { return stacks.kind(s).matches("(IRON|DIAMOND)_(SWORD|CHESTPLATE|HOE|AXE).*") ? max : 0; }
    @Override public ItemStack withDamage(ItemStack s, int damage) { return with(s, "d", damage == 0 ? "" : "" + damage); }
    @Override public boolean repairs(ItemStack s, ItemStack m) {
        return base(m).equals(stacks.kind(s).startsWith("IRON") ? "IRON_INGOT" : "DIAMOND");
    }
    @Override public boolean repairMaterial(ItemStack s) { return Set.of("IRON_INGOT", "DIAMOND").contains(base(s)); }
    /** El juego solo mira el material: los datos de un plugin no cambian lo que repara. */
    private String base(ItemStack s) { return stacks.kind(s).replace("#pdc", ""); }
    @Override public boolean foreign(ItemStack s) { return stacks.kind(s).contains("#pdc"); }
}
