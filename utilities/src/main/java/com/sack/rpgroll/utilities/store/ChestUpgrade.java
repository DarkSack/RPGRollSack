package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** Cambiar en su sitio un cofre puesto por uno mejor, con todo lo que guarda. Solo hilo principal. */
public final class ChestUpgrade {
    private final DeviceService devices;
    private final UtilitiesItems items;
    private final UtilitiesRegistry registry;
    private final PlayerSaves saves;
    private final AuditLog audit;

    public ChestUpgrade(DeviceService devices, UtilitiesItems items, UtilitiesRegistry registry, PlayerSaves saves, AuditLog audit) {
        this.devices = devices;
        this.items = items;
        this.registry = registry;
        this.saves = saves;
        this.audit = audit;
    }

    /** En qué lo convertiría lo que lleva; vacío si no es un cofre con más huecos o ya guarda algo. */
    public Optional<ChestType> offered(Device d, ItemStack hand) {
        if (!(d.type instanceof ChestType now) || items.boundId(hand).isPresent()) return Optional.empty();
        return items.idOf(hand).flatMap(registry::get).filter(ChestType.class::isInstance).map(ChestType.class::cast)
                .filter(t -> t.inventorySize() > now.inventorySize());
    }

    /** Gasta el de la mano y, cuando la base confirma, le da el viejo; si falla, le devuelve el suyo. */
    public void run(Player p, Device d, ChestType to) {
        boolean free = p.getGameMode() == GameMode.CREATIVE;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!devices.ready(d)) return;
        if (!free) {
            p.getInventory().setItemInMainHand(hand.getAmount() == 1 ? null : hand.asQuantity(hand.getAmount() - 1));
            saves.touch(p);
        }
        devices.retype(d, to).whenComplete((v, ex) -> {
            audit.record(p.getName(), ex == null ? "chest.upgrade" : "chest.upgrade.failed", d.id.toString(),
                    d.type.id() + " -> " + to.id() + (ex == null ? "" : " " + ex));
            if (free) return;
            give(p, d, items.create(ex == null ? d.type : to, 1));
            saves.touch(p);
            saves.second(); // el que se llevó y el que dio, en su archivo a la vez que en la base
        });
    }

    /** A la mano si quedó libre; si no cabe o se fue, al suelo junto al cofre. */
    private static void give(Player p, Device d, ItemStack what) {
        if (!p.isOnline()) {
            drop(d, what);
        } else if (p.getInventory().getItemInMainHand().isEmpty()) {
            p.getInventory().setItemInMainHand(what);
        } else {
            p.getInventory().addItem(what).values().forEach(left -> drop(d, left));
        }
    }

    private static void drop(Device d, ItemStack what) {
        Location at = d.location();
        at.getWorld().dropItemNaturally(at, what);
    }
}
