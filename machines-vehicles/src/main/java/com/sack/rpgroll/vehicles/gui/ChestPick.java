package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.vehicles.vehicle.Attendant;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Elegir en el mundo el cofre del que toma, o en el que deja, quien atiende una planta: el siguiente clic derecho del jugador. */
public final class ChestPick implements Listener {
    private static final int WAIT = 600;

    private record Asked(Vehicle v, boolean entry, int until) {}

    private final Attendant plants;
    private final LangManager lang;
    /** Lo más larga que puede ser una zona de perforista, y sus galerías. */
    private final int longest, widest;
    private final Map<UUID, Asked> asked = new HashMap<>();

    public ChestPick(Attendant plants, LangManager lang, int longest, int widest) {
        this.longest = longest;
        this.widest = widest;
        this.plants = plants;
        this.lang = lang;
    }

    Attendant plants() { return plants; }
    int longest() { return longest; }
    int widest() { return widest; }

    void ask(Player p, Vehicle v, boolean entry) {
        asked.put(p.getUniqueId(), new Asked(v, entry, Bukkit.getCurrentTick() + WAIT));
        lang.send(p, entry ? "staff.pick_from" : "staff.pick_to");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Asked a = asked.remove(p.getUniqueId()); // antes de preguntar a las protecciones, que avisan con este mismo evento
        if (a == null || Bukkit.getCurrentTick() > a.until() || a.v().world == null) return;
        e.setCancelled(true);
        String no = plants.choose(p, a.v(), e.getClickedBlock(), a.entry());
        if (no != null) {
            asked.put(p.getUniqueId(), a);
            lang.send(p, no, "reach", (int) plants.reach());
            return;
        }
        lang.send(p, a.entry() ? "staff.from_set" : "staff.to_set");
        p.playSound(p, Sound.BLOCK_BARREL_CLOSE, .7f, 1.3f);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { asked.remove(e.getPlayer().getUniqueId()); }
}
