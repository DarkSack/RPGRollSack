package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.network.DeviceGrid;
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

import java.util.Collection;
import java.util.function.BiConsumer;

/** El medidor de flujo: un ítem de mano que, con clic derecho en una tubería, un conducto o algo conectado a ellos, enseña su red; en un cable de señales, si está encendido. */
public final class FlowMeter implements Listener {
    public static final String ID = "flow_meter";
    public static final String PERM = "rpgutilities.transport.use";

    private final LangManager lang;
    private final Collection<DeviceGrid> grids;
    private final ChunkIndex index;
    private final BiConsumer<Player, Device> menu;
    private final Signals signals;

    /**
     * @param grids las redes de todo lo que llevan
     * @param menu  abre las de esa pieza
     */
    public FlowMeter(LangManager lang, Collection<DeviceGrid> grids, ChunkIndex index, BiConsumer<Player, Device> menu, Signals signals) {
        this.signals = signals;
        this.lang = lang;
        this.grids = grids;
        this.index = index;
        this.menu = menu;
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, ID);
        meta.setItemModel(new NamespacedKey("rpgroll_utilities", ID));
        meta.displayName(lang.component("item." + ID + ".name"));
        item.setItemMeta(meta);
        return item;
    }

    private static boolean isMeter(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        return meta != null && ID.equals(meta.getPersistentDataContainer().get(UtilitiesItems.ID_KEY, PersistentDataType.STRING));
    }

    /** En NORMAL, antes que el menú del dispositivo (HIGH). En lo que no toca ninguna tubería no hace nada. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || !isMeter(e.getItem())) return;
        BlockPos pos = BlockPos.of(e.getClickedBlock());
        Device d = index.whole(pos).orElse(null);
        if (d == null) return;
        boolean closed = d.type instanceof SwitchType && !SwitchType.open(d);
        boolean signal = d.type instanceof SignalType;
        if (!closed && !signal && grids.stream().allMatch(g -> g.graph().networksOf(pos).isEmpty())
                && Crossings.touching(grids, pos).isEmpty()) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!p.hasPermission(PERM)) lang.send(p, "pipe.no_permission");
        else if (closed) lang.send(p, "pipe.closed");
        else if (signal) signals.source(d.pos).ifPresentOrElse(from -> lang.send(p, "pipe.signal_on", "x", from.x(), "y", from.y(), "z", from.z()),
                () -> lang.send(p, "pipe.signal_off"));
        else menu.accept(p, d);
    }
}
