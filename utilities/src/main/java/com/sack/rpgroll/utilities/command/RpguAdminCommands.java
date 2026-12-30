package com.sack.rpgroll.utilities.command;

import com.sack.rpgroll.utilities.order.OrderAdmin;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.disk.DiskRescue;
import com.sack.rpgroll.utilities.energy.EnergyService;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.FluidRoutes;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.scheduler.UtilitiesScheduler;
import com.sack.rpgroll.utilities.storage.Backups;
import com.sack.rpgroll.utilities.storage.Database;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import com.sack.rpgroll.utilities.machine.WorkMachine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Subcomandos de administración de {@code /rpgu}. Cada uno mira {@code rpgutilities.admin}; lo destructivo pide
 * {@code confirm}. La base se consulta fuera del hilo principal y la respuesta (y todo lo que toca el mundo) vuelve a él.
 */
public final class RpguAdminCommands {
    public static final String PERM = "rpgutilities.admin";
    public static final List<String> SUBS = List.of("admin", "reload", "give", "inspect", "debug", "performance",
            "modules", "integrations", "validate", "backup", "restore", "machine", "audit", "recipe", "blocks");

    /** Lo que solo el plugin sabe hacer. */
    public interface Host {
        /** Config, idioma, performance, security, energy, recetas y menús; no storage.yml. */
        void reload();

        /** Alterna el registro detallado; devuelve si quedó activo. */
        boolean toggleDebug();

        /** Expansión -> versión y tipos que aportó. */
        Map<String, String> modules();

        /** Soft-depend -> presente. */
        Map<String, Boolean> integrations();

        /** Problemas encontrados en las configuraciones, ya redactados; vacío si todo está bien. */
        List<String> validate();

        /** Los problemas de recipes.yml tal como está ahora, ya redactados, sin recargar nada; vacío si todo está bien. */
        List<String> validateRecipes();

        /** Los problemas de las carpetas blocks/ tal como están ahora, ya redactados, sin aplicar nada. */
        default List<String> validateBlocks() { return List.of(); }

        /** Los problemas de las carpetas blocks/ que dejó la última lectura (arranque o recarga), ya redactados. */
        default List<String> blockProblems() { return List.of(); }

        /** Un ítem guardado en la base; aparte porque sin servidor no se puede crear. */
        default ItemStack item(byte[] bytes) { return ItemStack.deserializeBytes(bytes); }

        /** Los ids de bloque cuyos cambios de la última recarga piden reiniciar. */
        default List<String> restartPending() { return List.of(); }

        /** Abre el menú principal de Utilities (que lista la sección de administración). */
        default void openAdminMenu(Player p) { }
    }

    private final LangManager lang;
    private final Path dataFolder;
    private final Database db;
    private final DeviceRepository repo;
    private final ChunkIndex index;
    private final DeviceService devices;
    private final AuditLog audit;
    private final UtilitiesItems items;
    private final UtilitiesRegistry registry;
    private final UtilitiesScheduler scheduler;
    private final Executor main;
    private final Host host;
    private EnergyService energy;
    private DeviceGrid pipes;
    private PipeStats pipeStats;
    /** Ítems de {@code give} que no son dispositivos (la batería portátil); cada llamada crea uno nuevo. */
    private final Map<String, Supplier<ItemStack>> extras = new java.util.LinkedHashMap<>();

    public RpguAdminCommands(LangManager lang, Path dataFolder, Database db, DeviceRepository repo, ChunkIndex index,
            DeviceService devices, AuditLog audit, UtilitiesItems items, UtilitiesRegistry registry,
            UtilitiesScheduler scheduler, Executor main, Host host) {
        this.lang = lang;
        this.dataFolder = dataFolder;
        this.db = db;
        this.repo = repo;
        this.index = index;
        this.devices = devices;
        this.audit = audit;
        this.items = items;
        this.registry = registry;
        this.scheduler = scheduler;
        this.main = main;
        this.host = host;
    }

    /** @param args lo que sigue al subcomando */
    public void handle(CommandSender s, String sub, String[] args) {
        if (!s.hasPermission(PERM)) {
            lang.send(s, "rpgu.no_permission");
            return;
        }
        switch (sub) {
            case "admin" -> admin(s, args);
            case "reload" -> reload(s);
            case "give" -> give(s, args);
            case "inspect" -> inspect(s);
            case "debug" -> lang.send(s, host.toggleDebug() ? "rpgu.debug.on" : "rpgu.debug.off");
            case "performance" -> performance(s);
            case "modules" -> modules(s);
            case "integrations" -> integrations(s);
            case "validate" -> validate(s, host.validate());
            case "recipe" -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("validate")) {
                    validate(s, host.validateRecipes());
                } else {
                    lang.send(s, "rpgu.usage_recipe");
                }
            }
            case "blocks" -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("validate")) {
                    validate(s, host.validateBlocks());
                } else {
                    lang.send(s, "rpgu.usage_blocks");
                }
            }
            case "backup" -> backup(s);
            case "restore" -> restore(s, args);
            case "machine" -> machine(s, args);
            case "audit" -> audit(s, args);
            default -> lang.send(s, "rpgu.usage");
        }
    }

    /** Añade a {@code /rpgu give} un ítem que no es un dispositivo. */
    public void extraItem(String id, Supplier<ItemStack> factory) {
        extras.put(id, factory);
    }

    /** Los mismos ítems extra para {@code /dar}: una sola lista para los dos comandos. */
    public Map<String, Supplier<ItemStack>> extraItems() {
        return java.util.Collections.unmodifiableMap(extras);
    }

    public List<String> complete(String[] args) {
        String sub = args[0].toLowerCase(Locale.ROOT);
        String cur = args[args.length - 1];
        List<String> out = new ArrayList<>();
        switch (sub) {
            case "give" -> {
                if (args.length == 2) {
                    Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                } else if (args.length == 3) {
                    out.addAll(registry.ids());
                    out.addAll(extras.keySet());
                } else if (args.length == 4) {
                    out.addAll(List.of("1", "16", "64"));
                }
            }
            case "admin" -> {
                if (args.length == 2) {
                    out.addAll(List.of("energy", "network"));
                    if (rescue != null) out.add("disk");
                    if (orders != null) out.add("orders");
                } else if (args[1].equalsIgnoreCase("orders")) {
                    if (args.length == 3) out.add("cancel");
                    else if (args.length == 5) out.add("confirm");
                } else if (args[1].equalsIgnoreCase("disk")) {
                    if (args.length == 3) out.addAll(List.of("list", "restore"));
                    else if (args.length == 4 && args[2].equalsIgnoreCase("list")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                    else if (args.length == 5 && args[2].equalsIgnoreCase("restore")) out.add("confirm");
                } else if (args.length == 3) {
                    out.addAll(args[1].equalsIgnoreCase("energy") ? List.of("set", "add")
                            : args[1].equalsIgnoreCase("network") ? List.of("inspect") : List.of());
                }
            }
            case "recipe", "blocks" -> {
                if (args.length == 2) {
                    out.add("validate");
                }
            }
            case "restore" -> {
                if (args.length == 2) {
                    out.addAll(backupNames());
                } else if (args.length == 3) {
                    out.add("confirm");
                }
            }
            case "machine" -> {
                if (args.length == 2) {
                    out.addAll(List.of("list", "remove", "recover"));
                } else if (args.length == 3 && args[1].equalsIgnoreCase("list")) {
                    Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                } else if (args.length == 4 && args[1].equalsIgnoreCase("remove")) {
                    out.add("confirm");
                }
            }
            default -> { }
        }
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(cur.toLowerCase(Locale.ROOT))).toList();
    }

    /** El servicio de energía, para {@code admin energy} y {@code admin network}; hasta entonces no hacen nada. */
    public void energy(EnergyService energy) {
        this.energy = energy;
    }

    private DiskRescue rescue;

    /** Para {@code admin disk}; hasta entonces no hace nada. */
    public void disks(DiskRescue rescue) {
        this.rescue = rescue;
    }

    private OrderAdmin orders;

    /** Para {@code admin orders}; hasta entonces no hace nada. */
    public void orders(OrderAdmin orders) {
        this.orders = orders;
    }

    private List<FluidRoutes> liquids = List.of();
    private Collection<DeviceGrid> grids = List.of();
    private Crossings crossings;
    private java.util.function.Function<Device, FarChests.Seen> seen;

    /** Las redes de tuberías y de conductos, y las cuatro con sus puentes y enlaces, para {@code admin network inspect}. */
    public void pipes(DeviceGrid pipes, PipeStats stats, List<FluidRoutes> liquids, Collection<DeviceGrid> grids, Crossings crossings,
            java.util.function.Function<Device, FarChests.Seen> seen) {
        this.seen = seen;
        this.grids = grids;
        this.crossings = crossings;
        this.pipes = pipes;
        this.pipeStats = stats;
        this.liquids = liquids;
    }

    private void admin(CommandSender s, String[] a) {
        String what = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        if (energy != null && what.equals("energy")) {
            energyCmd(s, Arrays.copyOfRange(a, 1, a.length));
        } else if (energy != null && what.equals("network")) {
            networkCmd(s, Arrays.copyOfRange(a, 1, a.length));
        } else if (rescue != null && what.equals("disk")) {
            rescue.handle(s, Arrays.copyOfRange(a, 1, a.length));
        } else if (orders != null && what.equals("orders")) {
            orders.handle(s, Arrays.copyOfRange(a, 1, a.length));
        } else if (s instanceof Player p) {
            host.openAdminMenu(p);
        } else {
            lang.send(s, "rpgu.player_only");
        }
    }

    /** {@code energy set <n>} (n >= 0) o {@code energy add <n>} (también negativo), sobre el dispositivo que se mira. */
    private void energyCmd(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        String op = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        Long parsed = null;
        try {
            parsed = a.length == 2 ? Long.valueOf(a[1]) : null;
        } catch (NumberFormatException e) {
            // queda en null: es un uso incorrecto
        }
        boolean set = op.equals("set");
        if (parsed == null || !(set || op.equals("add")) || (set && parsed < 0)) {
            lang.send(s, "energy.admin.usage");
            return;
        }
        long amount = parsed;
        Block b = p.getTargetBlockExact(5);
        Device d = b == null ? null : index.whole(BlockPos.of(b)).filter(x -> x.type.energy() != null
                && x.type.energy().capacity() > 0).orElse(null);
        if (d == null) {
            lang.send(s, "energy.admin.none");
            return;
        }
        long before = EnergySpec.stored(d);
        EnergySpec.setStored(d, set ? amount : SafeMath.add(before, amount)); // recorta a [0, capacidad]
        long after = EnergySpec.stored(d);
        audit.record(s.getName(), "energy.admin." + op, d.id.toString(), before + " \u2192 " + after);
        lang.send(s, "energy.admin.done", "type", UtilitiesItems.typeName(lang, d.type.id()),
                "before", UtilitiesItems.number(before), "after", UtilitiesItems.number(after));
    }

    /** {@code network inspect}: las redes de la pieza que se mira y sus 5 dispositivos con más energía. */
    private void networkCmd(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        if (a.length != 1 || !a[0].equalsIgnoreCase("inspect")) {
            lang.send(s, "energy.admin.usage");
            return;
        }
        Block b = p.getTargetBlockExact(5);
        BlockPos pos = b == null ? null : BlockPos.of(b);
        List<EnergyService.NetworkInfo> nets = pos == null ? List.of() : energy.networksAt(pos);
        Pipes.View tubes = pos == null || pipes == null ? null : Pipes.view(pipes, pos);
        if (tubes != null) {
            lang.send(s, "pipe.network", "pipes", tubes.pipes(), "ends", tubes.ends().size(), "stores", tubes.stores(), "machines", tubes.machines(),
                    "moved", tubes.ends().stream().mapToLong(pipeStats::lastMinute).sum());
            for (Device d : tubes.indexers()) {
                FarChests.Seen sees = seen.apply(d);
                lang.send(s, "pipe.indexer", "x", d.pos.x(), "y", d.pos.y(), "z", d.pos.z(), "count", sees.loaded(), "far", sees.far());
            }
        }
        var links = pos == null ? List.<Device>of() : Crossings.touching(grids, pos);
        for (Device d : links) {
            boolean receives = d.type instanceof LinkType t && t.receives(d);
            lang.send(s, "pipe.crossing", "type", UtilitiesItems.typeName(lang, d.type.id()), "x", d.pos.x(), "y", d.pos.y(), "z", d.pos.z(),
                    "why", receives ? lang.raw("menu.receiver.senders", "count", crossings.senders(d).size()) : lang.raw("menu.crossing.why." + crossings.why(d).id()));
        }
        boolean wet = !links.isEmpty();
        for (FluidRoutes r : pos == null ? List.<FluidRoutes>of() : liquids) {
            FluidRoutes.View v = r.view(pos);
            if (v == null) continue;
            wet = true;
            lang.send(s, "pipe.liquid", "kind", lang.raw("pipe.kind." + r.carry().id()), "pieces", v.pieces(), "tanks", v.tanks().size(),
                    "valves", v.valves().size(), "moved", UtilitiesItems.number(v.tanks().stream().mapToLong(t -> r.received(t.device())).sum()));
        }
        if (nets.isEmpty()) {
            if (tubes != null || wet) return;
            lang.send(s, "energy.admin.network.none");
            return;
        }
        for (EnergyService.NetworkInfo n : nets) {
            lang.send(s, "energy.admin.network.head", "id", n.id(), "nodes", n.nodes(),
                    "stored", UtilitiesItems.number(n.stored()), "capacity", UtilitiesItems.number(n.capacity()),
                    "moved", UtilitiesItems.number(n.movedLastCycle()),
                    "throughput", UtilitiesItems.number(n.throughput()));
        }
        for (EnergyService.NodeInfo n : energy.topNodes(pos, 5)) {
            lang.send(s, "energy.admin.network.node", "pos", n.pos().x() + " " + n.pos().y() + " " + n.pos().z(),
                    "type", UtilitiesItems.typeName(lang, n.type()), "stored", UtilitiesItems.number(n.stored()));
        }
    }

    private void reload(CommandSender s) {
        try {
            host.reload();
        } catch (RuntimeException e) {
            lang.send(s, "rpgu.reload.error", "error", String.valueOf(e.getMessage()));
            return;
        }
        lang.send(s, "rpgu.reload.done");
        // Sin validate(): su «Todo en orden» no sería verdad, porque aquí solo se miran las recetas
        host.validateRecipes().forEach(p -> lang.send(s, "rpgu.validate.problem", "problem", p));
        host.blockProblems().forEach(p -> lang.send(s, "rpgu.validate.problem", "problem", p)); // la recarga ya leyó blocks/
        List<String> pending = host.restartPending();
        if (!pending.isEmpty()) lang.send(s, "rpgu.blocks.restart_pending", "ids", String.join(", ", pending));
    }

    private void give(CommandSender s, String[] a) {
        if (a.length < 2) {
            lang.send(s, "rpgu.usage_give");
            return;
        }
        Player target = Bukkit.getPlayerExact(a[0]);
        if (target == null) {
            lang.send(s, "rpgu.player_offline", "player", a[0]);
            return;
        }
        String id = a[1].toLowerCase(Locale.ROOT);
        Supplier<ItemStack> extra = extras.get(id);
        Optional<DeviceType> type = registry.get(id);
        if (type.isEmpty() && extra == null) {
            lang.send(s, "rpgu.unknown_type", "type", a[1]);
            return;
        }
        int amount = 1;
        if (a.length > 2) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(a[2])));
            } catch (NumberFormatException e) {
                lang.send(s, "rpgu.usage_give");
                return;
            }
        }
        String name;
        if (extra != null) {
            for (int i = 0; i < amount; i++) {
                give(target, extra.get()); // uno a uno: cada ítem trae su propia identidad (la batería, su reserva)
            }
            // La batería va en item.*, los materiales en material.* y los de una expansión en device.*
            name = java.util.stream.Stream.of("item." + id + ".name", "material." + id + ".name").filter(k -> !k.equals(lang.raw(k)))
                    .findFirst().map(lang::raw).orElseGet(() -> UtilitiesItems.typeName(lang, id));
        } else {
            give(target, items.create(type.get(), amount));
            name = UtilitiesItems.typeName(lang, id);
        }
        audit.record(s.getName(), extra != null ? "item.admin.give" : "device.admin.give", id,
                target.getName() + " x" + amount);
        lang.send(s, "rpgu.give.done", "amount", amount, "type", name, "player", target.getName());
    }

    /** Al inventario; lo que no cabe, a los pies. Hilo principal. */
    private static void give(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
    }

    private void inspect(CommandSender s) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        Block b = p.getTargetBlockExact(6);
        Optional<Device> d = b == null ? Optional.empty() : index.at(BlockPos.of(b));
        if (d.isEmpty()) {
            lang.send(s, "rpgu.inspect.none");
            return;
        }
        Device x = d.get();
        lang.send(s, "rpgu.inspect.head", "id", x.id, "type", UtilitiesItems.typeName(lang, x.type.id()));
        lang.send(s, "rpgu.inspect.owner", "owner", x.owner);
        lang.send(s, "rpgu.inspect.state", "state", lang.raw("state." + x.state.name()), "busy",
                lang.raw(x.busy ? "rpgu.inspect.busy_yes" : "rpgu.inspect.busy_no"));
        lang.send(s, "rpgu.inspect.data", "data", String.valueOf(x.data));
    }

    private void performance(CommandSender s) {
        var st = scheduler.stats();
        lang.send(s, "rpgu.performance", "active", st.active(), "sleeping", st.sleeping(),
                "micros", st.lastTickNanos() / 1000, "over", st.ticksOverBudget(), "level", scheduler.level().name());
    }

    private void modules(CommandSender s) {
        Map<String, String> m = host.modules();
        if (m.isEmpty()) {
            lang.send(s, "rpgu.modules.none");
        }
        m.forEach((name, info) -> lang.send(s, "rpgu.modules.line", "name", name, "info", info));
    }

    private void integrations(CommandSender s) {
        host.integrations().forEach((name, present) -> lang.send(s,
                present ? "rpgu.integrations.present" : "rpgu.integrations.absent", "name", name));
    }

    private void validate(CommandSender s, List<String> problems) {
        if (problems.isEmpty()) {
            lang.send(s, "rpgu.validate.ok", "types", registry.ids().size());
        }
        problems.forEach(p -> lang.send(s, "rpgu.validate.problem", "problem", p));
    }

    private void backup(CommandSender s) {
        Backups.backup(db, dataFolder.resolve("backups"), dataFolder, lang.raw("backup.mysql"))
                .whenComplete((path, ex) -> main.execute(() -> {
                    if (ex != null) {
                        Throwable c = ex.getCause() == null ? ex : ex.getCause();
                        lang.send(s, "rpgu.backup.failed", "error", String.valueOf(c.getMessage()));
                        return;
                    }
                    audit.record(s.getName(), "backup", path.getFileName().toString(), "");
                    lang.send(s, "rpgu.backup.done", "name", path.getFileName().toString().replace(".db", ""));
                }));
    }

    private List<String> backupNames() {
        Path dir = dataFolder.resolve("backups");
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> f = Files.list(dir)) {
            return f.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".db"))
                    .map(n -> n.substring(0, n.length() - 3)).filter(Backups::validName).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private void restore(CommandSender s, String[] a) {
        if (a.length == 0) {
            lang.send(s, "rpgu.usage_restore");
            return;
        }
        if (!Backups.restorable(db, dataFolder)) { // solo sustituye <datos>/data.db de SQLite
            lang.send(s, "rpgu.restore.unsupported");
            return;
        }
        if (!backupNames().contains(a[0])) {
            lang.send(s, "rpgu.restore.unknown", "name", a[0]);
            return;
        }
        if (a.length < 2 || !a[1].equalsIgnoreCase("confirm")) {
            lang.send(s, "rpgu.restore.confirm", "name", a[0]);
            return;
        }
        Backups.scheduleRestore(dataFolder, a[0]);
        audit.record(s.getName(), "restore.scheduled", a[0], "");
        lang.send(s, "rpgu.restore.scheduled", "name", a[0]);
    }

    private void machine(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(a, Math.min(1, a.length), a.length);
        switch (sub) {
            case "list" -> list(s, rest);
            case "remove" -> remove(s, rest);
            case "recover" -> recover(s, rest);
            default -> lang.send(s, "rpgu.usage_machine");
        }
    }

    private void list(CommandSender s, String[] a) {
        if (a.length == 0) {
            lang.send(s, "rpgu.usage_machine");
            return;
        }
        OfflinePlayer p = Players.find(a[0]);
        if (p == null) {
            lang.send(s, "rpgu.player_unknown", "player", a[0]);
            return;
        }
        repo.byOwner(p.getUniqueId()).whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            lang.send(s, "rpgu.machine.list_head", "player", a[0], "count", rows.size());
            rows.forEach(r -> lang.send(s, "rpgu.machine.list_line", "line", RpguCommand.line(lang, r, true)));
        }));
    }

    private static UUID parseId(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void remove(CommandSender s, String[] a) {
        UUID id = a.length == 0 ? null : parseId(a[0]);
        if (id == null) {
            lang.send(s, "rpgu.usage_machine");
            return;
        }
        if (a.length < 2 || !a[1].equalsIgnoreCase("confirm")) {
            lang.send(s, "rpgu.machine.remove_confirm", "id", id);
            return;
        }
        repo.loadById(id).whenComplete((row, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (row.isEmpty()) {
                lang.send(s, "rpgu.machine.not_found", "id", id);
                return;
            }
            if (index.byId(id).map(d -> d.busy).orElse(false)) {
                lang.send(s, "rpgu.machine.busy");
                return;
            }
            DeviceRow r = row.get();
            devices.remove(id, r.pos(), r.owner(), registry.get(r.type()).orElse(null))
                    .whenComplete((v, ex2) -> main.execute(() -> {
                        if (ex2 != null) {
                            lang.send(s, "rpgu.db_error");
                            return;
                        }
                        audit.record(s.getName(), "device.admin.remove", id.toString(), r.type() + " " + r.owner());
                        lang.send(s, "rpgu.machine.removed", "id", id);
                    }));
        }));
    }

    private void recover(CommandSender s, String[] a) {
        UUID id = a.length == 0 ? null : parseId(a[0]);
        if (id == null || !(s instanceof Player admin)) {
            lang.send(s, id == null ? "rpgu.usage_machine" : "rpgu.player_only");
            return;
        }
        repo.loadById(id).whenComplete((row, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (row.isEmpty()) {
                lang.send(s, "rpgu.machine.not_found", "id", id);
                return;
            }
            DeviceRow r = row.get();
            Optional<DeviceType> type = registry.get(r.type());
            if (type.isEmpty()) {
                giveContent(admin, r);
                return;
            }
            if (r.pos() == null) { // forma de ítem: el ítem se perdió; solo uno de los dos podrá colocarse
                finishRecover(admin, type.get(), r);
            } else if (r.broken()) {
                recoverPlaced(admin, type.get(), r);
            } else {
                // Colocada y sin marca de rota: solo si en su posición no está el portador (fila obsoleta).
                devices.isStale(id, r.pos(), type.get()).thenAccept(stale -> {
                    if (stale) {
                        recoverPlaced(admin, type.get(), r);
                    } else if (!giveHiddenOfLoaded(admin, type.get(), id)) {
                        lang.send(s, "rpgu.machine.not_recoverable", "id", id);
                    }
                });
            }
        }));
    }

    /** De un tipo apagado o borrado no hay máquina que dar, ni está cargada: solo lo que lleva dentro, de la base. */
    private void giveContent(Player admin, DeviceRow r) {
        if (r.inventory() == null || r.inventory().isEmpty()) {
            giveBin(admin, r);
            return;
        }
        repo.takeSlots(r.id(), r.inventory().keySet()).whenComplete((taken, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(admin, "rpgu.db_error");
                return;
            }
            taken.values().forEach(b -> give(admin, host.item(b)));
            audit.record(admin.getName(), "device.admin.recover.hidden", r.id().toString(), r.type() + " " + taken.size());
            lang.send(admin, "rpgu.machine.recovered_hidden", "count", taken.size(), "id", r.id());
        }));
    }

    /** Lo primero que quede en sus compartimentos, solo lo que cabe en el inventario: el resto sigue en la base para la próxima vez. */
    private void giveBin(Player admin, DeviceRow r) {
        var full = r.bins() == null ? null : r.bins().entrySet().stream().filter(e -> e.getValue().amount() > 0).findFirst().orElse(null);
        if (full == null) {
            lang.send(admin, "rpgu.unknown_type", "type", r.type());
            return;
        }
        ItemStack one = host.item(full.getValue().item());
        int room = 0;
        for (ItemStack s : admin.getInventory().getStorageContents()) {
            if (s == null || s.isEmpty()) room += one.getMaxStackSize();
            else if (s.isSimilar(one)) room += Math.max(0, one.getMaxStackSize() - s.getAmount());
        }
        repo.takeBin(r.id(), full.getKey(), room).whenComplete((n, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(admin, "rpgu.db_error");
                return;
            }
            for (int left = n; left > 0; left -= one.getMaxStackSize()) give(admin, one.asQuantity(Math.min(left, one.getMaxStackSize())));
            audit.record(admin.getName(), "device.admin.recover.hidden", r.id().toString(), r.type() + " " + n + " " + one.getType());
            lang.send(admin, "rpgu.machine.recovered_hidden", "count", n, "id", r.id());
        }));
    }

    /**
     * Una máquina colocada y sana con ítems en ranuras que su archivo ya no tiene: los da y la deja en su sitio. Solo con
     * la máquina cargada (isStale acaba de cargar su chunk): se sacan de la memoria, porque de la base volverían con el
     * próximo guardado. false si no hay nada que dar.
     */
    private boolean giveHiddenOfLoaded(Player admin, DeviceType type, UUID id) {
        java.util.Set<Integer> hidden = type instanceof WorkMachine m ? m.hiddenSlots() : java.util.Set.of();
        List<ItemStack> taken = hidden.isEmpty() ? null : devices.takeSlots(id, hidden);
        if (taken == null || taken.isEmpty()) {
            return false;
        }
        taken.forEach(it -> give(admin, it));
        audit.record(admin.getName(), "device.admin.recover.hidden", id.toString(), type.id() + " " + taken.size());
        lang.send(admin, "rpgu.machine.recovered_hidden", "count", taken.size(), "id", id);
        return true;
    }

    /** La fila pasa a forma de ítem ANTES de dar nada: si cae aquí, la carga del chunk la reclama. */
    private void recoverPlaced(Player admin, DeviceType type, DeviceRow r) {
        repo.recoverToItemForm(r).whenComplete((ok, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(admin, "rpgu.db_error");
                return;
            }
            if (!ok) { // se movió mientras tanto: no se da nada
                lang.send(admin, "rpgu.machine.not_recoverable", "id", r.id());
                return;
            }
            devices.evict(r.id(), r.pos(), r.owner(), type);
            finishRecover(admin, type, r);
        }));
    }

    /**
     * Primero saca de la base lo de las ranuras escondidas y lo da; después la máquina. Si falla la base, la máquina sale
     * igual y lo escondido se queda con ella.
     */
    private void finishRecover(Player admin, DeviceType type, DeviceRow r) {
        java.util.Set<Integer> hidden = type instanceof WorkMachine m ? m.hiddenSlots() : java.util.Set.of();
        if (r.inventory() == null || r.inventory().keySet().stream().noneMatch(hidden::contains)) {
            giveRecovered(admin, type, r);
            return;
        }
        repo.takeSlots(r.id(), hidden).whenComplete((taken, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(admin, "rpgu.db_error");
            } else {
                taken.values().forEach(b -> give(admin, host.item(b)));
                audit.record(admin.getName(), "device.admin.recover.hidden", r.id().toString(),
                        r.type() + " " + taken.size());
            }
            giveRecovered(admin, type, r);
        }));
    }

    private void giveRecovered(Player admin, DeviceType type, DeviceRow r) {
        give(admin, items.createBound(type, r.id()));
        audit.record(admin.getName(), "device.admin.recover", r.id().toString(), r.type() + " " + r.owner());
        lang.send(admin, "rpgu.machine.recovered", "id", r.id());
    }

    private void audit(CommandSender s, String[] a) {
        int n = 10;
        if (a.length > 0) {
            try {
                n = Math.max(1, Math.min(50, Integer.parseInt(a[0])));
            } catch (NumberFormatException e) {
                lang.send(s, "rpgu.usage_audit");
                return;
            }
        }
        audit.last(n).whenComplete((lines, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (lines.isEmpty()) {
                lang.send(s, "rpgu.audit.empty");
            }
            lines.forEach(l -> lang.send(s, "rpgu.audit.line", "line", l));
        }));
    }
}
