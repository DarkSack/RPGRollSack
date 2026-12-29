package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.vehicle.Autopilot;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** El panel: energía, luces, bodega, módulos, escáner, cómo gira, la herramienta, cómo se maneja el brazo y la vista del piloto. */
public final class PanelMenu extends VehicleMenu {
    static final int ENERGY = 10, LIGHTS = 11, CARGO = 12, MODULES = 13, SCAN = 14, LOOK = 15, DRILL = 16, MINE = 21, ARM = 22, VIEW = 23;

    public PanelMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, v.def.offroad() > 0 ? "car" : "panel", 27);
    }

    @Override void paint() {
        setItem(ENERGY, icon(Material.REDSTONE, "energy", "energy", "stored", UtilitiesItems.number(v.energy), "capacity", UtilitiesItems.number(v.battery()),
                "percent", v.energy * 100 / v.battery(), "heat", Math.round(v.heat)));
        setItem(LIGHTS, v.option(Vehicle.LIGHTS_ON) ? icon(Material.GLOWSTONE_DUST, "lights_on", "lights_on") : v.option(Vehicle.LIGHTS_OFF) ? icon(Material.GUNPOWDER, "lights_off", "lights_off")
                : icon(Material.DAYLIGHT_DETECTOR, "lights_auto", "lights_auto"));
        setItem(SCAN, v.stats().has("scan") ? icon(Material.ECHO_SHARD, "scan", "scan", "cost", UtilitiesItems.number((long) v.stats().sum("scan-energy"))) : icon(Material.GRAY_DYE, "scan_none", "scan_none"));
        setItem(CARGO, icon(Material.CHEST, "cargo", "cargo", "used", v.cargoUsed(), "size", v.cargo().size()));
        setItem(MODULES, icon(Material.SMITHING_TABLE, "modules", "modules"));
        setItem(LOOK, v.option(Vehicle.LOOK) ? icon(Material.ENDER_EYE, "look_on", "look_on") : icon(Material.COMPASS, "look_off", "look_off"));
        String view = "view_" + v.view().key();
        ItemStack seen = icon(Material.SPYGLASS, view, view);
        seen.editMeta(m -> m.lore(List.of(lang.component("menu." + view + ".lore"), lang.component("menu.view_how"))));
        setItem(VIEW, seen);
        String mode = v.armMode().key();
        if (tank()) {
            String way = v.option(Vehicle.PUMP_OUT) ? "pump_out" : "pump_in";
            setItem(ARM, icon(Material.BUCKET, way, way, "fluid", v.fluid == null ? lang.raw("tank.empty") : menus.fluidName(v.fluid), "stored", buckets(v.mB), "capacity", buckets(v.tank())));
        } else if (v.paints()) {
            String line = "line_" + v.line().name().toLowerCase(java.util.Locale.ROOT) + (v.linePaint() == com.sack.rpgroll.vehicles.vehicle.Marks.Paint.WHITE ? "" : "_yellow");
            setItem(ARM, icon(v.linePaint().dye, line, line));
        } else setItem(ARM, v.armSlot() == null || v.lifts() ? icon(Material.GRAY_DYE, "closed", "arm_none") : icon(Material.LEVER, "arm_" + mode, "arm_" + mode));
        String who = "riders_" + v.riders().name().toLowerCase(java.util.Locale.ROOT);
        if (!mines() && !v.def.seats().isEmpty()) setItem(MINE, icon(Material.PLAYER_HEAD, who, who, "seats", v.def.seats().size()));
        else if (!mines()) setItem(MINE, icon(Material.GRAY_DYE, "closed", "mine_none"));
        else setItem(MINE, switch (Autopilot.job(v)) {
            case DRILL -> icon(Material.IRON_PICKAXE, "mine", "mine");
            case FELL -> icon(Material.IRON_AXE, "fell", "fell");
            case DIG -> icon(Material.IRON_SHOVEL, "dig", "dig");
        });
        setItem(DRILL, !v.switched() ? icon(Material.GRAY_DYE, "closed", "drill_arm") : v.drill ? icon(Material.LIME_DYE, "drill_on", "drill_on") : icon(Material.GRAY_DYE, "drill_off", "drill_off"));
    }

    /** Con RPGRoll-Workers y una herramienta que sepa usar, un trabajador puede llevarla. */
    private boolean mines() { return menus.pick() != null && Autopilot.job(v) != null; }

    /** Con depósito y sin brazo, el botón del brazo es el de la bomba. */
    private boolean tank() { return v.tank() > 0 && v.armSlot() == null; }

    public static String buckets(long mB) { return String.format(java.util.Locale.ROOT, mB % 1000 == 0 ? "%.0f" : "%.1f", mB / 1000.0); }

    @Override void click(int slot, InventoryClickEvent event) {
        switch (slot) {
            case CARGO -> new CargoMenu(player, v, menus).open();
            case MINE -> {
                if (mines()) new MineMenu(player, v, menus).open();
                else if (!v.def.seats().isEmpty()) {
                    v.riders(Vehicle.Riders.values()[(v.riders().ordinal() + 1) % 3]);
                    menus.service().changed(v);
                    player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                    paint();
                }
            }
            case MODULES -> new ModulesMenu(player, v, menus).open();
            case ARM -> { // izquierdo, el siguiente; derecho, el anterior
                if (tank()) {
                    v.options ^= Vehicle.PUMP_OUT;
                    menus.service().changed(v);
                    player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                    paint();
                    return;
                }
                if (v.paints()) { // izquierdo, el tipo; derecho, el color
                    v.nextLine(event.isRightClick());
                    menus.service().changed(v);
                    player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                    paint();
                    return;
                }
                if (v.armSlot() == null || v.lifts()) return;
                menus.service().arms().mode(v, v.armMode().step(event.isRightClick() ? -1 : 1), player);
                player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                paint();
            }
            case DRILL -> {
                if (!v.switched()) return;
                if (v.body == null || v.body.pilot() != player && !v.alone()) {
                    lang.send(player, "drive.outside");
                    return;
                }
                menus.service().toggleDrill(v, player);
                paint();
            }
            case LIGHTS -> { // solas, siempre, nunca
                int now = v.options & (Vehicle.LIGHTS_ON | Vehicle.LIGHTS_OFF);
                v.options = v.options & ~(Vehicle.LIGHTS_ON | Vehicle.LIGHTS_OFF) | (now == 0 ? Vehicle.LIGHTS_ON : now == Vehicle.LIGHTS_ON ? Vehicle.LIGHTS_OFF : 0);
                menus.service().changed(v);
                player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                paint();
            }
            case SCAN -> {
                String no = menus.service().scanner().start(v, player, org.bukkit.Bukkit.getCurrentTick());
                if (no != null) {
                    lang.send(player, no);
                    return;
                }
                menus.service().changed(v);
                close();
            }
            case LOOK, VIEW -> { // la vista, como el brazo: izquierdo, la siguiente; derecho, la anterior
                v.options = slot == LOOK ? v.options ^ Vehicle.LOOK : v.view().step(event.isRightClick() ? -1 : 1).in(v.options);
                menus.service().changed(v);
                player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                paint();
            }
            default -> { }
        }
    }
}
