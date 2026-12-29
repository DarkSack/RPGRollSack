package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Lo que borraron las papeleras por la red: a la auditoría, sumado, una vez por minuto. Solo hilo principal. */
public final class TrashLog {
    private record Key(UUID device, String what) {}

    private final AuditLog audit;
    private final Function<ItemStack, String> name;
    private final Map<Key, Long> burned = new LinkedHashMap<>();

    /** @param name cómo se apunta un objeto */
    public TrashLog(AuditLog audit, Function<ItemStack, String> name) {
        this.audit = audit;
        this.name = name;
    }

    void burned(Device d, ItemStack what, long n) { burned(d, name.apply(what), n); }

    void burned(Device d, String what, long n) {
        if (n > 0) burned.merge(new Key(d.id, what), n, Long::sum);
    }

    public void minute() {
        burned.forEach((k, n) -> audit.record("-", "trash.network", k.device().toString(), n + " " + k.what()));
        burned.clear();
    }

    /** Lo que alguien borró con el botón. */
    public void erased(String player, Device d, Map<String, Integer> all) {
        all.forEach((what, n) -> audit.record(player, "trash.erase", d.id.toString(), n + " " + what));
    }

    public String name(ItemStack s) { return name.apply(s); }
}
