package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Una vez por segundo guarda a los que metieron o sacaron algo, justo después de mandar a la base el otro lado. Así una caída solo
 * puede separar lo de ese segundo. Lo movido a mano se apunta sumado en la auditoría.
 */
public final class PlayerSaves {
    private record Key(String who, UUID device, String action, String item) {}

    private final Runnable flush;
    private final AuditLog audit;
    private final Function<ItemStack, String> name;
    private final Set<Player> unsaved = new LinkedHashSet<>();
    private final Map<Key, Integer> moved = new LinkedHashMap<>();

    /**
     * @param flush manda a la base lo movido
     * @param name  cómo se apunta un objeto en la auditoría
     */
    public PlayerSaves(Runnable flush, AuditLog audit, Function<ItemStack, String> name) {
        this.flush = flush;
        this.audit = audit;
        this.name = name;
    }

    /** Su inventario cambió junto con algo de la base. */
    public void touch(Player p) {
        unsaved.add(p);
    }

    /** + metió en esa pieza, − sacó. */
    public void moved(Player p, Device d, ItemStack what, int signed) {
        if (signed == 0) return;
        touch(p);
        moved.merge(new Key(p.getName(), d.id, signed > 0 ? "store.put" : "store.take", name.apply(what)), Math.abs(signed), Integer::sum);
    }

    public void second() {
        if (!unsaved.isEmpty()) {
            flush.run();
            players();
        }
        record();
    }

    /** Apunta lo movido desde la última vez; al apagar, lo del último segundo. */
    public void record() {
        moved.forEach((k, n) -> audit.record(k.who(), k.action(), k.device().toString(), n + " " + k.item()));
        moved.clear();
    }

    /**
     * Los archivos de quienes movieron algo; justo detrás de cada guardado de la base, sea de quien sea. Lo del cursor no está en su
     * archivo: quien lleve algo se guarda otra vez, hasta que lo suelte.
     */
    public void players() {
        unsaved.removeIf(p -> {
            if (!p.isConnected()) return true; // lo guardó el servidor
            p.saveData();
            return p.getItemOnCursor() == null || p.getItemOnCursor().isEmpty();
        });
    }

    /** Si lo que movió ya está en su archivo. */
    public boolean saved(Player p) {
        return !unsaved.contains(p);
    }
}
