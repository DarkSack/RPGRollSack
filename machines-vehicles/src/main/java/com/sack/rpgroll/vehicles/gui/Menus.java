package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.vehicles.vehicle.VehicleItems;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;

/** Lo que comparten los menús. {@code fluids}: el nombre de un líquido por su id. {@code pick}: null sin RPGRoll-Workers. */
public record Menus(Plugin plugin, VehicleService service, VehicleItems items, Catalog catalog, LangManager lang, BiPredicate<Player, Vehicle> access,
                    UnaryOperator<String> fluids, ChestPick pick, Set<UUID> moving) {
    public Menus(Plugin plugin, VehicleService service, VehicleItems items, Catalog catalog, LangManager lang, BiPredicate<Player, Vehicle> access,
                 UnaryOperator<String> fluids, ChestPick pick) {
        this(plugin, service, items, catalog, lang, access, fluids, pick, new HashSet<>());
    }

    String fluidName(String fluid) { return fluids.apply(fluid); }

    /** Cada medio segundo. */
    public void refresh() {
        for (Player p : Bukkit.getOnlinePlayers()) if (GUIListener.getActiveGUI(p) instanceof VehicleMenu m) m.refresh();
    }

    /**
     * Algo pasó del jugador al vehículo o al revés: se guardan los dos al acabar el tick, uno detrás de otro. Si cada uno
     * esperara a su volcado, un corte entre ambos lo perdería o lo duplicaría.
     */
    void moved(Player p, Vehicle v) {
        service.changed(v);
        if (!moving.add(p.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            moving.remove(p.getUniqueId());
            service.save(v);
            if (p.isOnline()) p.saveData();
        });
    }
}
