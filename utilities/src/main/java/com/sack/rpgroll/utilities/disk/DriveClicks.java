package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Entry;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.Pockets;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Poner y quitar discos a mano. Solo hilo principal. */
public final class DriveClicks {
    /** GONE: mientras la base contestaba, el disco o el hueco dejaron de estar. LOADING: aún no se leyó lo de la unidad. */
    public enum Did { PUT, TOOK, NOTHING, NO_ROOM, COPY, INSIDE, UNKNOWN, INVENTORY_FULL, LOADING, GONE, ERROR }

    private final DiskStore store;
    private final DiskItems items;
    private final Stacks stacks;
    private final PlayerSaves saves;
    private final AuditLog audit;
    private final Predicate<Device> live;

    /** @param live si la unidad sigue en su sitio */
    public DriveClicks(DiskStore store, DiskItems items, Stacks stacks, PlayerSaves saves, AuditLog audit, Predicate<Device> live) {
        this.store = store;
        this.items = items;
        this.stacks = stacks;
        this.saves = saves;
        this.audit = audit;
        this.live = live;
    }

    public boolean disk(ItemStack s) { return !stacks.empty(s) && items.type(s).isPresent(); }

    /** Pone uno de esa casilla en el primer hueco libre. Con número hay que preguntar a la base: responde en {@code then}. */
    public void put(Player p, Device drive, int inventorySlot, Consumer<Did> then) {
        DriveType type = (DriveType) drive.type;
        ItemStack s = p.getInventory().getItem(inventorySlot);
        if (!disk(s)) {
            then.accept(Did.NOTHING);
            return;
        }
        if (!type.open(drive)) {
            then.accept(Did.LOADING);
            return;
        }
        if (type.free(drive) < 0) {
            then.accept(Did.NO_ROOM);
            return;
        }
        Optional<Ticket> number = items.ticket(s);
        if (number.isEmpty()) {
            then.accept(enter(p, drive, type, inventorySlot, s, null));
            return;
        }
        Ticket t = number.get();
        store.check(t).whenComplete((e, ex) -> {
            if (ex != null) {
                then.accept(Did.ERROR);
                return;
            }
            if (e == Entry.COPY || e == Entry.INSIDE) audit.record(p.getName(), "disk.copy", t.id().toString(), e.name());
            if (e != Entry.OK) {
                then.accept(Did.valueOf(e.name()));
                return;
            }
            // La base tardó: el jugador, su casilla y la unidad pueden haber cambiado
            ItemStack now = p.isConnected() ? p.getInventory().getItem(inventorySlot) : null;
            boolean same = !stacks.empty(now) && items.ticket(now).filter(t::equals).isPresent();
            then.accept(!same || !live.test(drive) || !type.open(drive) || type.free(drive) < 0 ? Did.GONE : enter(p, drive, type, inventorySlot, now, t));
        });
    }

    private Did enter(Player p, Device drive, DriveType type, int inventorySlot, ItemStack s, Ticket t) {
        if (t != null) store.enter(t, drive.id, p.getUniqueId());
        p.getInventory().setItem(inventorySlot, s.getAmount() == 1 ? stacks.air() : stacks.withAmount(s, s.getAmount() - 1));
        type.set(drive, type.free(drive), stacks.withAmount(s, 1));
        audit.record(p.getName(), "disk.put", drive.id.toString(), t == null ? "-" : t.id().toString());
        saves.touch(p);
        return Did.PUT;
    }

    /** Lo quita y lo da. */
    public Did take(Player p, Device drive, int slot) {
        DriveType type = (DriveType) drive.type;
        ItemStack s = drive.inventory.get(slot);
        if (stacks.empty(s)) return Did.NOTHING;
        if (!type.open(drive)) return Did.LOADING;
        if (Pockets.room(p, s, stacks) < 1) return Did.INVENTORY_FULL;
        String kind = type.kind(drive, slot);
        Disk in = type.disk(drive, slot).orElse(null);
        if (in != null) {
            s = store.leave(in.id(), p.getUniqueId()).map(t -> items.with(kind, t, in)).orElseGet(() -> items.blank(kind));
        }
        type.set(drive, slot, stacks.air());
        Pockets.give(p, s, 1, stacks);
        audit.record(p.getName(), "disk.take", drive.id.toString(), in == null ? "-" : in.id().toString());
        saves.touch(p);
        return Did.TOOK;
    }
}
