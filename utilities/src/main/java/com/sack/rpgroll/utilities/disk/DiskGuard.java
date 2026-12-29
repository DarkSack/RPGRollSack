package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Un disco con algo dentro, o una unidad que ya se usó, no se destruye en el suelo; al vacío sí cae, y se apunta para rescatarlo. */
public final class DiskGuard implements Listener {
    /** Las formas de desaparecer que no son que alguien lo tenga, se junte con otro o se descargue. */
    private static final Set<EntityRemoveEvent.Cause> LOST = Set.of(EntityRemoveEvent.Cause.OUT_OF_WORLD, EntityRemoveEvent.Cause.DEATH,
            EntityRemoveEvent.Cause.DESPAWN, EntityRemoveEvent.Cause.EXPLODE);

    private final DiskItems disks;
    private final UtilitiesItems items;
    private final DiskStore store;
    private final Predicate<String> drives;

    /** @param drives si ese id es de una unidad de discos */
    public DiskGuard(DiskItems disks, UtilitiesItems items, DiskStore store, Predicate<String> drives) {
        this.disks = disks;
        this.items = items;
        this.store = store;
        this.drives = drives;
    }

    private Optional<UUID> drive(ItemStack s) { return items.idOf(s).filter(drives).flatMap(id -> items.boundId(s)); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent e) {
        Item entity = e.getEntity();
        ItemStack s = entity.getItemStack();
        if (disks.ticket(s).isEmpty() && drive(s).isEmpty()) return;
        entity.setInvulnerable(true);
        entity.setUnlimitedLifetime(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof Item i) || !LOST.contains(e.getCause())) return;
        disks.ticket(i.getItemStack()).ifPresent(store::lost);
        drive(i.getItemStack()).ifPresent(store::lostDrive);
    }
}
