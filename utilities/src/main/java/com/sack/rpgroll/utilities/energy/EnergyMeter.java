package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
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
import java.util.function.Supplier;

/**
 * El medidor de energía: un ítem de mano, no un dispositivo. Clic derecho sobre un cable o un dispositivo con energía
 * cuenta en el chat las redes de esa pieza y, si es un dispositivo, su carga y su rol. Solo hilo principal.
 */
public final class EnergyMeter implements Listener {
    public static final String ID = "energy_meter";
    public static final String PERM = "rpgutilities.energy.use";

    private final LangManager lang;
    private final EnergyService energy;
    private final ChunkIndex index;
    /** La pila en blanco; las pruebas la cambian porque sin servidor no se crea un ItemStack. */
    private final Supplier<ItemStack> blank;

    public EnergyMeter(LangManager lang, EnergyService energy, ChunkIndex index) {
        this(lang, energy, index, () -> new ItemStack(Material.PAPER));
    }

    EnergyMeter(LangManager lang, EnergyService energy, ChunkIndex index, Supplier<ItemStack> blank) {
        this.lang = lang;
        this.energy = energy;
        this.index = index;
        this.blank = blank;
    }

    public ItemStack create() {
        ItemStack item = blank.get();
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, ID);
        meta.setItemModel(new NamespacedKey("rpgroll_utilities", ID));
        meta.displayName(lang.component("item." + ID + ".name"));
        item.setItemMeta(meta);
        return item;
    }

    static boolean isMeter(ItemStack item) {
        if (item == null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && ID.equals(meta.getPersistentDataContainer().get(UtilitiesItems.ID_KEY, PersistentDataType.STRING));
    }

    /**
     * En NORMAL, antes que el menú del dispositivo (HIGH, que no mira lo ya cancelado). Sobre una pieza sin energía
     * no hace nada: el ítem ni se coloca ni estorba.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || !isMeter(e.getItem())) {
            return;
        }
        BlockPos pos = BlockPos.of(e.getClickedBlock());
        if (index.whole(pos).map(d -> d.type.energy() == null).orElse(true)) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.hasPermission(PERM)) {
            show(p, pos);
        } else {
            lang.send(p, "energy.meter.no_permission");
        }
    }

    /** Cuenta lo que hay en la pieza; {@code false} si no es un cable ni un dispositivo con energía. */
    boolean show(Player p, BlockPos pos) {
        Device d = index.whole(pos).filter(x -> x.type.energy() != null).orElse(null);
        List<EnergyService.NetworkInfo> nets = energy.networksAt(pos);
        if (d == null && nets.isEmpty()) {
            return false;
        }
        if (d != null && d.type.energy().capacity() > 0) {
            EnergySpec spec = d.type.energy();
            lang.send(p, "energy.meter.device", "type", UtilitiesItems.typeName(lang, d.type.id()),
                    "stored", UtilitiesItems.number(Math.min(EnergySpec.stored(d), spec.capacity())),
                    "capacity", UtilitiesItems.number(spec.capacity()),
                    "role", lang.raw("energy.role." + d.type.energyRole(d).name()));
        }
        if (nets.isEmpty()) {
            lang.send(p, "energy.meter.no_network");
        }
        for (EnergyService.NetworkInfo n : nets) {
            lang.send(p, "energy.meter.network", "id", n.id(), "nodes", n.nodes(),
                    "stored", UtilitiesItems.number(n.stored()), "capacity", UtilitiesItems.number(n.capacity()),
                    "moved", UtilitiesItems.number(n.movedLastCycle()),
                    "throughput", UtilitiesItems.number(n.throughput()));
        }
        return true;
    }
}
