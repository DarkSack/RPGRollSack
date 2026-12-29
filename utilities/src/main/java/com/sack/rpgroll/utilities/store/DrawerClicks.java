package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;

/** Los clics en el frente de un cajón; quien llama ya miró el permiso. Solo hilo principal. */
public final class DrawerClicks {
    public enum Did { NOTHING, PUT, PUT_ALL, TOOK, MENU, OTHER_ITEM, FULL, POCKETS_FULL, NO_STACK, NO_FORMS }

    /** Dos clics derechos dentro de estos ticks guardan todo lo que lleves de eso. */
    private static final int DOUBLE = 10;
    private static final int HOTBAR = 9;

    private record Last(UUID device, ItemStack item, long at) {}

    private final Stacks stacks;
    private final LongSupplier now;
    private final PlayerSaves saves;
    private final Map<Player, Last> last = new WeakHashMap<>();

    /** @param now en ticks */
    public DrawerClicks(Stacks stacks, LongSupplier now, PlayerSaves saves) {
        this.stacks = stacks;
        this.now = now;
        this.saves = saves;
    }

    /** El cajón al que un segundo clic de ese jugador aún le guardaría todo. */
    public Optional<UUID> recent(Player p) {
        Last l = last.get(p);
        return l == null || now.getAsLong() - l.at() > DOUBLE ? Optional.empty() : Optional.of(l.device());
    }

    /** Guarda lo de la mano; a la segunda, todo lo igual del inventario. Agachado y con la mano vacía, el menú. */
    public Did right(Player p, Device d, int bin) {
        if (!ItemPusher.ready(d)) return Did.NOTHING;
        ItemStack hand = p.getInventory().getItemInMainHand();
        boolean empty = stacks.empty(hand);
        if (empty && p.isSneaking()) return Did.MENU;
        Last before = last.remove(p);
        if (before != null && before.device().equals(d.id) && now.getAsLong() - before.at() <= DOUBLE
                && (empty || stacks.similar(hand, before.item()))) {
            return all(p, d, before.item());
        }
        if (empty) return Did.NOTHING;
        if (stacks.maxStack(hand) == 1) return Did.NO_STACK;
        DrawerType type = (DrawerType) d.type;
        if (type.holder(d, hand) < 0) {
            if (!type.free(d, bin)) return Did.OTHER_ITEM;
            if (!type.suits(hand)) return Did.NO_FORMS;
        }
        int in = type.insert(d, hand, bin, false);
        last.put(p, new Last(d.id, stacks.withAmount(hand, 1), now.getAsLong()));
        if (in == 0) return Did.FULL;
        p.getInventory().setItemInMainHand(in == hand.getAmount() ? null : stacks.withAmount(hand, hand.getAmount() - in));
        saves.moved(p, d, hand, in);
        return Did.PUT;
    }

    private Did all(Player p, Device d, ItemStack what) {
        ItemStack[] has = p.getInventory().getStorageContents();
        int moved = 0;
        for (int i = 0; i < has.length; i++) {
            if (stacks.empty(has[i]) || !stacks.similar(has[i], what)) continue;
            int in = ((DrawerType) d.type).insert(d, has[i], -1, false);
            if (in == 0) break;
            p.getInventory().setItem(i, in == has[i].getAmount() ? null : stacks.withAmount(has[i], has[i].getAmount() - in));
            moved += in;
        }
        if (moved == 0) return Did.NOTHING;
        saves.moved(p, d, what, moved);
        return Did.PUT_ALL;
    }

    /** Guarda en esos cajones todo lo que lleva y ya tiene sitio en uno, menos la barra; cuánto. */
    public int stow(Player p, List<Device> drawers) {
        ItemStack[] has = p.getInventory().getStorageContents();
        int all = 0;
        for (int i = HOTBAR; i < has.length; i++) {
            if (stacks.empty(has[i])) continue;
            int left = has[i].getAmount();
            for (Device d : drawers) {
                int in = left == 0 ? 0 : ((DrawerType) d.type).insert(d, stacks.withAmount(has[i], left), false);
                saves.moved(p, d, has[i], in);
                left -= in;
            }
            if (left == has[i].getAmount()) continue;
            all += has[i].getAmount() - left;
            p.getInventory().setItem(i, left == 0 ? null : stacks.withAmount(has[i], left));
        }
        return all;
    }

    /** Saca una pila, o uno si está agachado; solo lo que cabe. */
    public Did left(Player p, Device d, int bin) {
        DrawerType type = (DrawerType) d.type;
        if (!ItemPusher.ready(d) || type.amount(d, bin) == 0) return Did.NOTHING;
        ItemStack what = type.item(d, bin);
        int room = Pockets.room(p, what, stacks);
        if (room == 0) return Did.POCKETS_FULL;
        int out = type.take(d, bin, Math.min(room, p.isSneaking() ? 1 : stacks.maxStack(what)));
        Pockets.give(p, what, out, stacks);
        saves.moved(p, d, what, -out);
        return Did.TOOK;
    }

    /**
     * Qué hueco toca ese punto del frente: con cuatro, por cuartos, de izquierda a derecha y de arriba abajo para quien lo mira; en el
     * que compacta, la mayor arriba y las otras dos abajo.
     *
     * @param face la cara del frente, en el orden de {@code BlockPos.neighbours()}
     * @param hit  dentro del bloque, de 0 a 1
     */
    public static int bin(DrawerType t, int face, Vector hit) {
        if (t.bins().size() == 1 && !t.compacts() || t.compacts() && hit.getY() >= 0.5) return 0;
        double right = switch (face) {
            case 0 -> 1 - hit.getX(); // el norte se mira hacia el sur
            case 1 -> hit.getX();
            case 2 -> 1 - hit.getZ();
            default -> hit.getZ();
        };
        return (t.compacts() ? 1 : hit.getY() >= 0.5 ? 0 : 2) + (right >= 0.5 ? 1 : 0);
    }
}
