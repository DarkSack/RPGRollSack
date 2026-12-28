package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.vehicles.drive.Fan;
import com.sack.rpgroll.vehicles.vehicle.Autopilot;
import com.sack.rpgroll.vehicles.vehicle.MineJob;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** La zona de un perforista o de un talador: hasta dónde, cuántas galerías o qué ancho, en qué cofre descarga, y empezar o parar. */
public final class MineMenu extends VehicleMenu {
    static final int LENGTH = 10, LANES = 11, ZONE = 12, CHEST = 14, GO = 16, BACK = 18;
    /** Los pasos del largo, y con cuánto empieza. */
    private static final int STEP = 8, FIRST = 16, LANES_FIRST = 3;

    private final boolean fells;

    public MineMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, "mine", Autopilot.fells(v) ? "fell" : "mine", 27);
        fells = Autopilot.fells(v);
    }

    private int length() { return Math.min(v.mine() == null ? FIRST : v.mine().zone().length(), menus.pick().longest()); }

    private int lanes() { return Math.min(v.mine() == null ? LANES_FIRST : v.mine().zone().lanes(), most(length())); }

    private int most(int length) { return fells ? menus.pick().widest() : Math.min(menus.pick().widest(), Fan.most(length, v.def.tunnelWidth())); }

    private boolean on() { return v.mine() != null && v.mine().on(); }

    @Override void paint() {
        MineJob j = v.mine();
        int lanes = lanes(), wide = lanes * (fells ? Autopilot.PLOT : v.def.tunnelWidth());
        setItem(LENGTH, icon(Material.STICK, "mine_length", "mine_length", "length", length(), "max", menus.pick().longest()));
        if (fells) setItem(LANES, icon(Material.OAK_SAPLING, "fell_lanes", "fell_lanes", "max", most(length()) * Autopilot.PLOT, "width", wide));
        else setItem(LANES, icon(Material.LADDER, "mine_lanes", "mine_lanes", "lanes", lanes, "max", most(length()), "width", wide));
        if (fells) setItem(ZONE, icon(Material.FILLED_MAP, "mine_zone", "fell_zone", "length", length(), "width", wide));
        else setItem(ZONE, icon(Material.FILLED_MAP, "mine_zone", "mine_zone", "length", length(), "width", wide, "height", v.def.tunnelHeight()));
        BlockPos c = v.leaveIn;
        setItem(CHEST, icon(Material.CHEST, "cargo", "mine_chest", "chest", c == null ? lang.raw("menu.staff.none") : c.x() + " " + c.y() + " " + c.z()));
        String done = j == null ? "0" : String.valueOf(Math.min(j.lane(), j.zone().lanes()));
        String doing = v.manned() ? lang.raw("status." + v.status) : lang.raw(Autopilot.text(v, "waiting"));
        if (fells) setItem(GO, on() ? icon(Material.LIME_DYE, "drill_on", "fell_on", "status", doing) : icon(Material.GRAY_DYE, "drill_off", "fell_off"));
        else if (on()) setItem(GO, icon(Material.LIME_DYE, "drill_on", "mine_on", "done", done, "lanes", lanes, "status", doing));
        else setItem(GO, icon(Material.GRAY_DYE, "drill_off", "mine_off", "done", done, "lanes", lanes));
        setItem(BACK, back());
    }

    @Override void click(int slot, InventoryClickEvent event) {
        int way = event.isRightClick() ? -1 : 1;
        switch (slot) {
            case BACK -> new PanelMenu(player, v, menus).open();
            case LENGTH -> set(Math.clamp(length() + (long) way * STEP, STEP, menus.pick().longest()), lanes());
            case LANES -> set(length(), Math.clamp(lanes() + way * 2L, 1, most(length())));
            case ZONE -> {
                if (v.mine() == null || !on()) set(length(), lanes()); // desde donde está ahora
                close();
                for (int i = 0; i < 12; i++) Bukkit.getScheduler().runTaskLater(menus.plugin(), () -> {
                    if (player.isOnline() && v.world != null) menus.service().autopilot().show(player, v);
                }, 1 + i * 10L);
            }
            case CHEST -> {
                if (event.isShiftClick()) {
                    menus.pick().plants().forget(v);
                    paint();
                } else {
                    menus.pick().ask(player, v, false);
                    close();
                }
            }
            case GO -> {
                if (on()) menus.service().autopilot().stop(v);
                else if (v.body != null && v.body.pilot() != null && v.body.pilot() != player) lang.send(player, "drive.busy");
                else if (!say(menus.service().autopilot().assign(v, length(), lanes(), true))) {
                    if (menus.service().ridden(player) == v) player.leaveVehicle(); // el sitio es del perforista
                    lang.send(player, Autopilot.text(v, v.leaveIn == null ? "started_no_chest" : "started"));
                }
                sound();
            }
            default -> { }
        }
    }

    private void set(int length, int lanes) {
        if (!say(menus.service().autopilot().assign(v, length, Math.min(lanes, most(length)), false))) sound();
    }

    /** Si hay un motivo para que no, se lo dice. */
    private boolean say(String no) {
        if (no != null) lang.send(player, no);
        return no != null;
    }

    private void sound() {
        player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
        paint();
    }
}
