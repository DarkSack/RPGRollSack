package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/** El ítem de un disco: su tipo, su número si guarda algo, y lo que enseña de dentro. */
public final class DiskItems {
    static final NamespacedKey DISK_KEY = new NamespacedKey("rpgroll_utilities", "disk");
    /** Lo más que puede pesar un objeto, ya en bytes, para entrar en un disco. */
    static final int MAX_ITEM = 32_768;
    /** Cuántos objetos nombra en su lore. */
    private static final int NAMED = 5;

    private final UtilitiesItems items;
    private final LangManager lang;
    private final Stacks stacks;
    private final Supplier<ItemStack> paper;
    private final Function<String, String> model;
    private final Predicate<String> disks;
    private final Predicate<String> drives;

    /**
     * @param paper  la pila en blanco
     * @param model  el modelo de cada tipo
     * @param disks  si ese id es de un disco
     * @param drives si ese id es de una unidad de discos
     */
    public DiskItems(UtilitiesItems items, LangManager lang, Stacks stacks, Supplier<ItemStack> paper, Function<String, String> model,
                     Predicate<String> disks, Predicate<String> drives) {
        this.items = items;
        this.lang = lang;
        this.stacks = stacks;
        this.paper = paper;
        this.model = model;
        this.disks = disks;
        this.drives = drives;
    }

    /** El tipo de disco; vacío si no lo es, o si ya no existe. */
    public Optional<String> type(ItemStack s) { return items.idOf(s).filter(disks); }

    /** El tipo de uno sin número y sin nada cambiado: el único que sirve en recetas. */
    public Optional<String> blankId(ItemStack s) { return type(s).filter(t -> ticket(s).isEmpty()); }

    /** Vacío en uno que no guarda nada. */
    public Optional<Ticket> ticket(ItemStack s) {
        ItemMeta meta = s == null ? null : s.getItemMeta();
        String raw = meta == null ? null : meta.getPersistentDataContainer().get(DISK_KEY, PersistentDataType.STRING);
        int cut = raw == null ? -1 : raw.indexOf(':');
        if (cut < 0) return Optional.empty();
        try {
            return Optional.of(new Ticket(UUID.fromString(raw.substring(0, cut)), raw.substring(cut + 1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Uno sin número: no guarda nada y se apila. */
    public ItemStack blank(String type) {
        ItemStack item = paper.get();
        ItemMeta meta = item.getItemMeta();
        base(meta, type);
        item.setItemMeta(meta);
        return item;
    }

    /** Uno con número, con lo que lleva ahora. */
    public ItemStack with(String type, Ticket t, Disk content) {
        ItemStack item = paper.get();
        ItemMeta meta = item.getItemMeta();
        base(meta, type);
        meta.getPersistentDataContainer().set(DISK_KEY, PersistentDataType.STRING, t.id() + ":" + t.key());
        meta.setMaxStackSize(1);
        meta.lore(lore(content));
        item.setItemMeta(meta);
        return item;
    }

    private void base(ItemMeta meta, String type) {
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, type);
        meta.setItemModel(NamespacedKey.fromString(model.apply(type)));
        meta.displayName(lang.component("device." + type + ".name"));
    }

    /** Bytes, distintos, los que más tiene y cuántos más hay. */
    public List<Component> lore(Disk d) {
        List<Component> out = new ArrayList<>(List.of(
                lang.component("item.disk.bytes", "used", UtilitiesItems.number(d.used()), "bytes", UtilitiesItems.number(d.bytes())),
                lang.component("item.disk.lines", "count", d.lines(), "max", Disk.LINES)));
        List<Integer> most = IntStream.range(0, Disk.LINES).boxed().filter(i -> d.amount(i) > 0)
                .sorted(Comparator.comparingLong(d::amount).reversed()).limit(NAMED).toList();
        for (int i : most) out.add(lang.component("item.disk.item", "item", name(d.item(i)), "count", UtilitiesItems.number(d.amount(i))));
        if (d.lines() > most.size()) out.add(lang.component("item.disk.more", "count", d.lines() - most.size()));
        return out;
    }

    private static Component name(ItemStack s) {
        Component name = s.effectiveName();
        return name == null ? Component.empty() : name;
    }

    /** Si puede entrar en un disco: nada que lleve otros objetos dentro, y nada enorme. */
    public boolean fits(ItemStack s) {
        if (stacks.carries(s) || ticket(s).isPresent()) return false;
        if (items.boundId(s).isPresent() && items.idOf(s).filter(drives).isPresent()) return false;
        return stacks.toBytes(s).length <= MAX_ITEM;
    }
}
