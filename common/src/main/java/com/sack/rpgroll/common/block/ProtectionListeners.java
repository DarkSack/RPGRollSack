package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

/**
 * Pregunta a quien protege zonas cancelando {@link BlockPlaceEvent} y {@link BlockBreakEvent} y no conoce
 * {@link BlockPermissionEvent}: plugins de protección de otros y nuestros módulos de {@link #OWN_GUARDS}.
 * <p>
 * El evento de prueba va directo a sus listeners, sin publicarlo. No lo reciben los que anotan roturas de verdad: los
 * MONITOR y el resto de nuestros módulos, que podrían soltar el bloque, quitar una cerradura o pagar un oficio.
 */
final class ProtectionListeners {

    /** Nuestros listeners que solo vetan. Uno con efectos no puede estar aquí: tiene que usar BlockPermissionEvent. */
    static final Set<String> OWN_GUARDS = Set.of(
            "com.sack.rpgroll.guilds.guild.territory.GuildTerritoryProtectionListener",
            "com.sack.rpgroll.dungeons.listener.DungeonProtectionListener",
            "com.sack.rpgroll.dungeons.natural.site.RuinLockListener",
            "com.sack.rpgroll.structures.project.SiteGuard",
            "com.sack.rpgroll.utilities.device.DeviceListener");

    private ProtectionListeners() {
    }

    /** @param item lo que se quiere colocar; null = no se sabe */
    static boolean allows(BlockPermissionEvent query, ItemStack item) {

        boolean breaking = query.action() == BlockPermissionEvent.Action.BREAK;
        List<RegisteredListener> guards = Arrays.stream((breaking ? BlockBreakEvent.getHandlerList()
                : BlockPlaceEvent.getHandlerList()).getRegisteredListeners()).filter(ProtectionListeners::guards).toList();
        if (guards.isEmpty()) {
            return true;
        }

        Block block = query.getBlock();
        // Subclases anónimas: quien mira la clase del evento distingue la prueba de una rotura de verdad.
        if (breaking) {
            BlockBreakEvent probe = new BlockBreakEvent(block, query.getPlayer()) {
            };
            probe.setDropItems(false);
            probe.setExpToDrop(0);
            ask(guards, probe);
            return !probe.isCancelled();
        }

        BlockPlaceEvent probe = new BlockPlaceEvent(block, block.getState(), block.getRelative(BlockFace.DOWN),
                item == null ? new ItemStack(Material.BARRIER) : item, query.getPlayer(), true, EquipmentSlot.HAND) {
        };
        ask(guards, probe);
        return !probe.isCancelled() && probe.canBuild();
    }

    private static void ask(List<RegisteredListener> guards, Event probe) {
        for (RegisteredListener registered : guards) {
            try {
                registered.callEvent(probe);
            } catch (Exception | LinkageError failure) {
                // Como en cualquier evento: el fallo de un plugin se anota y se sigue preguntando a los demás.
                Bukkit.getLogger().log(Level.WARNING, "No se pudo consultar la protección de "
                        + registered.getPlugin().getName(), failure);
            }
        }
    }

    private static boolean guards(RegisteredListener registered) {

        Plugin plugin = registered.getPlugin();
        String listener = registered.getListener().getClass().getName();
        return registered.getPriority() != EventPriority.MONITOR && plugin.isEnabled()
                && !ProtectionProviders.askedByApi(plugin.getName())
                && (!listener.startsWith("com.sack.rpgroll.") || OWN_GUARDS.contains(listener))
                && Arrays.stream(BlockPermissionEvent.getHandlerList().getRegisteredListeners())
                        .noneMatch(answers -> answers.getPlugin() == plugin);
    }
}
