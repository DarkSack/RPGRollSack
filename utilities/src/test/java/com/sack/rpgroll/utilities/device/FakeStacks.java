package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.machine.Filter;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

import static org.mockito.Mockito.withSettings;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pilas falsas: un mock de ItemStack con cantidad y «tipo» guardados aparte (sin servidor no se puede crear uno real).
 * Lo que va antes de {@code #} es su {@code Material}: «IRON_INGOT#renamed» es hierro, pero no similar a «IRON_INGOT».
 */
public final class FakeStacks implements Stacks {
    /** Sin recordar las llamadas, para las pruebas con miles de vueltas: si no, se acaba la memoria. */
    public boolean light;

    /** Compartido entre hilos: el de la base también crea pilas al leer. */
    private final Map<ItemStack, String> kind = java.util.Collections.synchronizedMap(new IdentityHashMap<>());
    /** Máximo de una pila según su «tipo». */
    public ToIntFunction<String> max = k -> 64;
    /** Lo que una prueba necesite de más en cada pila (su nombre, por ejemplo), según su «tipo». */
    public BiConsumer<String, ItemStack> setup = (k, s) -> { };

    public String kind(ItemStack s) { return kind.get(s); }

    public ItemStack of(String k, int amount) {
        // k es null si la pila viene de otro FakeStacks
        Material type = k == null ? null : Material.getMaterial(k.split("#")[0]);
        ItemStack s = light ? mock(ItemStack.class, withSettings().stubOnly()) : mock(ItemStack.class);
        when(s.getAmount()).thenReturn(amount);
        when(s.getType()).thenReturn(type);
        kind.put(s, k);
        setup.accept(k, s);
        return s;
    }

    @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
    @Override public boolean similar(ItemStack a, ItemStack b) { return kind.get(a).equals(kind.get(b)); }
    @Override public int maxStack(ItemStack s) { return max.applyAsInt(kind.get(s)); }
    @Override public ItemStack withAmount(ItemStack s, int amount) { return of(kind.get(s), amount); }
    @Override public byte[] toBytes(ItemStack s) { return (kind.get(s) + ":" + s.getAmount()).getBytes(StandardCharsets.UTF_8); }
    /** En un «tipo» como {@code IRON_SWORD#name,wear}, lo que va detrás de {@code #} son sus partes. */
    @Override public ItemStack without(ItemStack s, Set<Filter.Part> parts) {
        String[] k = kind.get(s).split("#");
        String left = k.length < 2 ? "" : Arrays.stream(k[1].split(","))
                .filter(x -> parts.stream().noneMatch(p -> x.startsWith(p.name().toLowerCase(Locale.ROOT)))).collect(Collectors.joining(","));
        return of(left.isEmpty() ? k[0] : k[0] + "#" + left, 1);
    }
    @Override public boolean carries(ItemStack s) { return kind.get(s).endsWith("#full"); }
    @Override public ItemStack air() { return of("AIR", 0); }
    @Override public ItemStack fromBytes(byte[] b) {
        String[] p = new String(b, StandardCharsets.UTF_8).split(":");
        return of(p[0], Integer.parseInt(p[1]));
    }
}
