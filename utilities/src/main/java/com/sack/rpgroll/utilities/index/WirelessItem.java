package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.index.WirelessReach.Why;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** La terminal inalámbrica: un clic en una terminal la liga, y un clic al aire abre la suya. */
public final class WirelessItem implements Listener {
    static final NamespacedKey BOUND_KEY = new NamespacedKey("rpgroll_utilities", "terminal");

    /** Dónde estaba su terminal al ligarla. */
    public record Bound(UUID terminal, BlockPos where) {}

    private final UtilitiesItems items;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TerminalAccess rights;
    private final WirelessReach reach;
    private final Supplier<ItemStack> paper;
    private final Function<String, String> model;
    private final Predicate<String> types;
    private final Predicate<Block> reacts;
    private final BiConsumer<Player, Bound> open;

    /**
     * @param paper la pila en blanco
     * @param model el modelo de cada tipo
     * @param types si ese id es de una inalámbrica
     * @param reacts si ese bloque hace algo con un clic
     * @param open  abre el menú de esa terminal; ya se sabe que llega
     */
    public WirelessItem(UtilitiesItems items, LangManager lang, ChunkIndex index, TerminalAccess rights, WirelessReach reach, Supplier<ItemStack> paper,
                        Function<String, String> model, Predicate<String> types, Predicate<Block> reacts, BiConsumer<Player, Bound> open) {
        this.items = items;
        this.lang = lang;
        this.index = index;
        this.rights = rights;
        this.reach = reach;
        this.paper = paper;
        this.model = model;
        this.types = types;
        this.reacts = reacts;
        this.open = open;
    }

    public ItemStack create(String id) {
        ItemStack item = paper.get();
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, id);
        meta.setItemModel(NamespacedKey.fromString(model.apply(id)));
        meta.setMaxStackSize(1);
        meta.displayName(lang.component("device." + id + ".name"));
        meta.lore(List.of(lang.component("item.wireless.unbound")));
        item.setItemMeta(meta);
        return item;
    }

    static Optional<Bound> bound(ItemStack s) {
        ItemMeta meta = s.getItemMeta();
        String raw = meta == null ? null : meta.getPersistentDataContainer().get(BOUND_KEY, PersistentDataType.STRING);
        if (raw == null) return Optional.empty();
        String[] p = raw.split(" ");
        try { // el mundo va al final: puede llevar espacios
            return Optional.of(new Bound(UUID.fromString(p[0]), new BlockPos(raw.split(" ", 5)[4], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]))));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return Optional.empty();
        }
    }

    /** Antes que el menú del bloque (HIGH). El clic al aire llega ya cancelado. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent e) {
        boolean block = e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (!block && e.getAction() != Action.RIGHT_CLICK_AIR || e.getHand() != EquipmentSlot.HAND || block && e.useInteractedBlock() == Event.Result.DENY) return;
        ItemStack s = e.getItem();
        if (s == null || items.idOf(s).filter(types).isEmpty()) return;
        Player p = e.getPlayer();
        if (block) {
            Device d = index.whole(BlockPos.of(e.getClickedBlock())).orElse(null);
            if (d != null && TerminalAccess.terminal(d)) {
                e.setCancelled(true);
                bind(p, s, d);
                return;
            }
            if (d != null || reacts.test(e.getClickedBlock())) return; // es para lo que está mirando
        }
        e.setCancelled(true);
        Bound to = bound(s).orElse(null);
        if (to == null) {
            lang.send(p, "device.wireless.unbound");
            return;
        }
        Why why = reach.of(p, to.terminal(), to.where());
        if (why == Why.OK) open.accept(p, to); else lang.send(p, key(why));
    }

    public static String key(Why why) { return "device.wireless." + why.name().toLowerCase(Locale.ROOT); }

    private void bind(Player p, ItemStack s, Device d) {
        if (!rights.may(p, d, Right.SEE)) {
            lang.send(p, "device.access-denied");
            return;
        }
        ItemMeta meta = s.getItemMeta();
        meta.getPersistentDataContainer().set(BOUND_KEY, PersistentDataType.STRING, d.id + " " + d.pos.x() + " " + d.pos.y() + " " + d.pos.z() + " " + d.pos.world());
        meta.lore(List.of(lang.component("item.wireless.bound", "x", d.pos.x(), "y", d.pos.y(), "z", d.pos.z(), "world", d.pos.world())));
        s.setItemMeta(meta);
        p.getInventory().setItemInMainHand(s);
        lang.send(p, "device.wireless.linked");
    }
}
