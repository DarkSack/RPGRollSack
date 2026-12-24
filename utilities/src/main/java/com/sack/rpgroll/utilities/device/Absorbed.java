package com.sack.rpgroll.utilities.device;

import com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Ítems y orbes que un recolector ya guardó. El mundo se guarda aparte de la base: tras una caída, lo recogido puede
 * volver a aparecer en el suelo. Quien lo recoge apunta su UUID con el contenido de la máquina ({@link Device#absorbed})
 * y aquí se borra al volver a cargarse.
 * <p>
 * Dos pilas que se funden en el suelo dejan una sola: la que queda lleva apuntadas las que se tragó, porque también
 * ellas volverían.
 */
public final class Absorbed implements Listener {
    /** Los de otro plugin en la entidad significan «no tocar»; este no. */
    public static final NamespacedKey MERGED = new NamespacedKey("rpgroll_utilities", "merged");
    /** shortcut: los más viejos se olvidan; una pila no llega, un orbe de muchas fusiones sí. Si importara, una tabla aparte. */
    static final int MAX = 128;
    private static final int BYTES = 16;

    private final Set<UUID> known;

    /** @param known lo apuntado antes de arrancar; lo de ahora ya no está en el mundo */
    public Absorbed(Set<UUID> known) {
        this.known = Set.copyOf(known);
    }

    /** El UUID de la entidad y los de las que se tragó. */
    public static List<UUID> of(Entity e) {
        List<UUID> out = new ArrayList<>(decode(e.getPersistentDataContainer().get(MERGED, PersistentDataType.BYTE_ARRAY)));
        out.add(e.getUniqueId());
        return out;
    }

    /** Lo que ya estaba cargado al activarse el plugin. */
    public void sweep(Iterable<World> worlds) {
        if (known.isEmpty()) return;
        for (World w : worlds) drop(w.getEntities());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLoad(EntitiesLoadEvent e) {
        if (!known.isEmpty()) drop(e.getEntities());
    }

    private void drop(List<Entity> entities) {
        for (Entity e : List.copyOf(entities)) if (known.contains(e.getUniqueId())) e.remove();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemMerge(ItemMergeEvent e) {
        var from = e.getEntity().getItemStack();
        var to = e.getTarget().getItemStack();
        if (from.getAmount() + to.getAmount() <= to.getMaxStackSize()) merged(e.getTarget(), e.getEntity()); // si no, sigue viva
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOrbMerge(ExperienceOrbMergeEvent e) {
        merged(e.getMergeTarget(), e.getMergeSource());
    }

    private static void merged(Entity into, Entity gone) {
        PersistentDataContainer pdc = into.getPersistentDataContainer();
        pdc.set(MERGED, PersistentDataType.BYTE_ARRAY, swallow(pdc.get(MERGED, PersistentDataType.BYTE_ARRAY),
                gone.getPersistentDataContainer().get(MERGED, PersistentDataType.BYTE_ARRAY), gone.getUniqueId()));
    }

    /** Las apuntadas en {@code into}, las de {@code gone} y {@code gone}; las últimas {@link #MAX}. */
    static byte[] swallow(byte[] into, byte[] gone, UUID goneId) {
        List<UUID> all = new ArrayList<>(decode(into));
        all.addAll(decode(gone));
        all.add(goneId);
        List<UUID> kept = all.subList(Math.max(0, all.size() - MAX), all.size());
        ByteBuffer out = ByteBuffer.allocate(kept.size() * BYTES);
        kept.forEach(id -> out.putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()));
        return out.array();
    }

    static List<UUID> decode(byte[] raw) {
        if (raw == null || raw.length % BYTES != 0) return List.of();
        ByteBuffer in = ByteBuffer.wrap(raw);
        List<UUID> out = new ArrayList<>();
        while (in.hasRemaining()) out.add(new UUID(in.getLong(), in.getLong()));
        return out;
    }
}
