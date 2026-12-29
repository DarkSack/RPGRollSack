package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.vehicles.vehicle.VehicleItems;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** {@code /vehiculos}: dónde están los tuyos. Con permiso, los de otro y volver a dar el ítem de uno guardado. */
final class VehiclesCommand implements TabExecutor {
    private static final String ADMIN = "rpgvehicles.admin";

    private final UtilitiesApi api;
    private final VehicleService service;
    private final VehicleItems items;
    private final Catalog catalog;
    private final LangManager lang;
    private final boolean debug;
    private final Runnable reload;

    VehiclesCommand(UtilitiesApi api, VehicleService service, VehicleItems items, Catalog catalog, LangManager lang, boolean debug, Runnable reload) {
        this.api = api;
        this.service = service;
        this.items = items;
        this.catalog = catalog;
        this.lang = lang;
        this.debug = debug;
        this.reload = reload;
    }

    @Override public boolean onCommand(CommandSender s, Command command, String label, String[] a) {
        String sub = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("load") && debug && s.hasPermission(ADMIN)) return load(s, a);
        if (sub.equals("recover") && s.hasPermission(ADMIN) && a.length == 2 && s instanceof Player p) {
            recover(p, a[1]);
            return true;
        }
        if (sub.equals("reload") && s.hasPermission(ADMIN)) {
            reload.run();
            lang.send(s, "command.reloaded", "vehicles", catalog.vehicles().size(), "modules", catalog.modules().size());
            catalog.problems().forEach(p -> lang.send(s, "command.problem", "problem", p));
            return true;
        }
        if (!sub.equals("list")) {
            lang.send(s, "command.usage");
            return true;
        }
        OfflinePlayer who = a.length > 1 && s.hasPermission(ADMIN) ? Bukkit.getOfflinePlayerIfCached(a[1]) : s instanceof Player p ? p : null;
        List<Vehicle> own = who == null ? List.of() : service.all().stream().filter(v -> v.owner.equals(who.getUniqueId())).toList();
        if (own.isEmpty()) lang.send(s, "command.none");
        for (Vehicle v : own) {
            lang.send(s, v.world == null ? "command.stored" : "command.out", "name", UtilitiesItems.typeName(lang, v.def.id()),
                    "id", v.id.toString().substring(0, 8), "world", String.valueOf(v.world), "x", (int) v.x, "y", (int) v.y, "z", (int) v.z,
                    "percent", v.energy * 100 / v.battery());
        }
        return true;
    }

    /** Da otra vez el ítem de uno que está en forma de ítem. No copia nada, pero quien lo coloque se queda con él: solo personal. */
    private void recover(Player p, String id) {
        List<Vehicle> found = service.all().stream().filter(v -> v.world == null && v.id.toString().startsWith(id)).toList();
        if (found.size() != 1) {
            lang.send(p, "command.none");
            return;
        }
        p.getInventory().addItem(items.of(found.getFirst())).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        lang.send(p, "command.recovered");
    }

    /** Para los bancos, con debug: sin nada, lo que cuesta la tarea; state, dock, tank y charge miran y ponen; dig, run (con la bodega llena), park y off ponen n vehículos de prueba. */
    private boolean load(CommandSender s, String[] a) {
        if (a.length == 1) {
            double[] c = service.cost();
            s.sendMessage(String.format(Locale.ROOT, "vehiculos=%d media=%.3f p99=%.3f", service.all().size(), c[0], c[1]));
            return true;
        }
        if (a[1].equals("state")) {
            for (Vehicle v : service.all()) {
                Player pilot = v.body == null ? null : v.body.pilot();
                s.sendMessage(String.format(Locale.ROOT, "id=%s tipo=%s mundo=%s x=%.3f y=%.3f z=%.3f yaw=%.1f vel=%.2f re=%d items=%d pilas=%d/%d piloto=%s estado=%s modulos=%s cuerpo=%b brazo=%s deposito=%s:%d hecho=%s:%d remolque=%s lleva=%s subida=%.2f color=%d opciones=%d",
                        v.id, v.def.id(), v.world, v.x, v.y, v.z, v.yaw, v.speed, v.energy, count(v.cargo()), v.cargoUsed(), v.cargo().size(),
                        pilot == null ? "-" : pilot.getName(), v.status, v.row().modules(), v.body != null, v.armMode().key(), v.fluid, v.mB, v.made, v.madeMb, v.tow == null ? "-" : v.tow.def.id(), v.hung != null ? v.hung.def.id() : v.lifting() < 2 ? v.carrying() : v.carrying() + "x" + v.lifting(), v.raised, v.color(), v.options));
            }
            return true;
        }
        if (a[1].equals("dock")) { // x y z
            org.bukkit.block.Block b = Bukkit.getWorlds().getFirst().getBlockAt(Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]));
            s.sendMessage(api.deviceAt(b).map(d -> "items=" + count(d.items()) + " re=" + EnergySpec.stored(d) + " liquido=" + (d.fluids().size() == 0 ? "-" : d.fluids().fluid(0) + ":" + d.fluids().amount(0))).orElse("nada"));
            return true;
        }
        if (a[1].equals("tank")) { // líquido, mB y, si no son todos, cuáles
            for (Vehicle v : service.all()) {
                if (a.length > 4 && !picked(v, a[4])) continue;
                v.fluid = a[2];
                v.mB = Math.min(v.tank(), Long.parseLong(a[3]));
                if (v.mB == 0) v.fluid = null;
            }
            return true;
        }
        if (a[1].equals("charge")) {
            for (Vehicle v : service.all()) if (a.length < 4 || picked(v, a[3])) v.energy = Math.min(v.battery(), Long.parseLong(a[2]));
            return true;
        }
        for (Vehicle v : List.copyOf(service.all())) if (v.auto) service.discard(v);
        if (a[1].equals("off") || !(s instanceof Player p)) return true;
        List<String> kinds = a.length < 4 ? List.of("light_drill") : a[3].equals("all") ? List.copyOf(catalog.vehicles().keySet()) : List.of(a[3].split(","));
        for (int i = 0; i < Integer.parseInt(a[2]); i++) {
            var def = catalog.vehicles().get(kinds.get(i % kinds.size()));
            Vehicle v = new Vehicle(UUID.randomUUID(), def, a[1].equals("dig") ? p.getUniqueId() : new UUID(0, 0), catalog, Stacks.BUKKIT);
            v.auto = true;
            v.drill = a[1].equals("run");
            for (int k = 0; v.drill && k < v.inputs(); k++) v.cargo().insert(new org.bukkit.inventory.ItemStack(org.bukkit.Material.RAW_IRON, 64), false);
            v.energy = v.battery();
            service.place(v, p.getWorld(), Math.round(p.getX()) + (i % 20 - 10) * (a.length > 4 ? Integer.parseInt(a[4]) : 3), p.getY(), Math.round(p.getZ()) + 4 + i / 20 * 4, 0); // load dig|run|park <n> [vehículos,con,comas | all] [separación]
        }
        return true;
    }

    /** Por el id de la máquina, o por estar a menos de 45 bloques de esa x. */
    private static boolean picked(Vehicle v, String which) {
        return which.matches("-?\\d+") ? Math.abs(v.x - Integer.parseInt(which)) <= 45 : v.def.id().equals(which);
    }

    private static int count(ItemHandler items) {
        int n = 0;
        for (int i = 0; i < items.size(); i++) n += items.get(i).getAmount();
        return n;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command command, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        boolean admin = s.hasPermission(ADMIN);
        if (a.length <= 1) {
            out.add("list");
            if (admin) out.addAll(List.of("recover", "reload"));
        } else if (admin && a.length == 2 && a[0].equals("recover")) {
            service.all().stream().filter(v -> v.world == null).map(v -> v.id.toString().substring(0, 8)).forEach(out::add);
        } else if (admin && a.length == 2 && a[0].equals("list")) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        String typed = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(typed));
        return out;
    }
}
